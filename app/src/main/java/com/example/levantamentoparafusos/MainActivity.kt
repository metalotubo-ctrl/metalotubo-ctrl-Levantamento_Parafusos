package com.example.levantamentoparafusos

import android.app.*
import android.os.*
import android.content.*
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.view.*
import android.widget.*
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    data class Regra(val dn:Int, val valvula:Int, val flange:Int, val rosca:String, val furos:Int)
    data class Item(val tipo:String, val dn:Int, val qtd:Int)

    private val regras = listOf(
        Regra(15,100,60,"M12",4), Regra(20,100,60,"M12",4), Regra(25,100,60,"M12",4),
        Regra(32,100,60,"M16",4), Regra(40,100,60,"M16",4), Regra(50,100,60,"M16",4), Regra(65,100,60,"M16",4),
        Regra(80,120,80,"M16",8), Regra(100,120,80,"M16",8), Regra(125,140,80,"M16",8),
        Regra(150,150,80,"M20",8), Regra(200,150,80,"M20",8)
    )
    private val itens = mutableListOf<Item>()
    private lateinit var resultado: TextView
    private lateinit var tipoSpin: Spinner
    private lateinit var dnSpin: Spinner
    private lateinit var qtdEdit: EditText

    override fun onCreate(b: Bundle?) { super.onCreate(b); montarUi(); carregarHistorico() }

    private fun montarUi() {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(28,32,28,28); setBackgroundColor(Color.rgb(250,250,250)) }
        root.addView(TextView(this).apply { text="Levantamento Parafusos"; textSize=24f; setTypeface(null,Typeface.BOLD); setTextColor(Color.rgb(38,50,56)) })
        tipoSpin = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Válvula","Flange")) }
        dnSpin = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, regras.map{"DN ${it.dn}"}) }
        qtdEdit = EditText(this).apply { hint="Quantidade"; inputType=2; textSize=18f }
        root.addView(label("Tipo")); root.addView(tipoSpin); root.addView(label("DN")); root.addView(dnSpin); root.addView(qtdEdit)
        root.addView(botao("Adicionar ao levantamento") { adicionar() })
        val linha = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        linha.addView(botao("Guardar", 1f) { guardarHistorico() }); linha.addView(botao("Limpar", 1f) { itens.clear(); atualizar() })
        root.addView(linha)
        val linha2 = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        linha2.addView(botao("Exportar PDF", 1f) { partilhar(exportarPdf()) }); linha2.addView(botao("Exportar XLS", 1f) { partilhar(exportarXls()) })
        root.addView(linha2)
        resultado = TextView(this).apply { textSize=16f; setTextColor(Color.BLACK); setPadding(0,20,0,0) }
        root.addView(ScrollView(this).apply { addView(resultado) }, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root); atualizar()
    }

    private fun label(t:String)=TextView(this).apply { text=t; textSize=14f; setPadding(0,18,0,4); setTextColor(Color.DKGRAY) }
    private fun botao(t:String, peso:Float?=null, acao:()->Unit)=Button(this).apply { text=t; setOnClickListener{acao()}; if(peso!=null) layoutParams=LinearLayout.LayoutParams(0,-2,peso).apply{setMargins(4,8,4,0)} }

    private fun adicionar() {
        val qtd = qtdEdit.text.toString().toIntOrNull() ?: return toast("Indique uma quantidade válida")
        val dn = regras[dnSpin.selectedItemPosition].dn
        itens.add(Item(tipoSpin.selectedItem.toString(), dn, qtd)); qtdEdit.setText(""); atualizar()
    }

    private fun texto(): String {
        val sb=StringBuilder("LEVANTAMENTO PARAFUSOS\n\n")
        if(itens.isEmpty()) sb.append("Sem itens.\n")
        val porTipo = itens.groupBy{it.tipo+it.dn}.values
        sb.append("Itens:\n")
        porTipo.forEach { g -> sb.append("${g.first().tipo} DN${g.first().dn} — ${g.sumOf{it.qtd}}\n") }
        val parafusos=TreeMap<String,Int>(); val porcas=TreeMap<String,Int>()
        itens.forEach { item ->
            val r=regras.first{it.dn==item.dn}; val comp= if(item.tipo=="Válvula") r.valvula else r.flange
            val total=item.qtd*r.furos
            parafusos["${r.rosca} x ${comp} mm"]=(parafusos["${r.rosca} x ${comp} mm"]?:0)+total
            porcas[r.rosca]=(porcas[r.rosca]?:0)+total
        }
        sb.append("\nParafusos:\n"); parafusos.forEach{(k,v)->sb.append("$k — $v un\n")}
        sb.append("\nPorcas:\n"); porcas.forEach{(k,v)->sb.append("$k — $v un\n")}
        return sb.toString()
    }
    private fun atualizar(){ resultado.text=texto() }
    private fun guardarHistorico(){ getSharedPreferences("hist",0).edit().putString("ultimo", texto()).apply(); toast("Levantamento guardado") }
    private fun carregarHistorico(){ val s=getSharedPreferences("hist",0).getString("ultimo",null); if(s!=null) resultado.text=s }

    private fun exportarXls(): File {
        val dir=File(cacheDir,"exports").apply{mkdirs()}; val f=File(dir,"levantamento.xls")
        f.writeText(texto().replace(" — ","\t"), Charsets.UTF_8); return f
    }
    private fun exportarPdf(): File {
        val dir=File(cacheDir,"exports").apply{mkdirs()}; val f=File(dir,"levantamento.pdf")
        val doc=PdfDocument(); val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create())
        val p=Paint().apply{ textSize=14f; color=Color.BLACK }; var y=40
        texto().lines().forEach { page.canvas.drawText(it,40f,y.toFloat(),p); y+=22 }
        doc.finishPage(page); FileOutputStream(f).use{doc.writeTo(it)}; doc.close(); return f
    }
    private fun partilhar(f:File){
        val uri: Uri = FileProvider.getUriForFile(this, packageName+".fileprovider", f)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{ type= if(f.name.endsWith("pdf")) "application/pdf" else "application/vnd.ms-excel"; putExtra(Intent.EXTRA_STREAM,uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}, "Partilhar"))
    }
    private fun toast(t:String)=Toast.makeText(this,t,Toast.LENGTH_SHORT).show()
}
