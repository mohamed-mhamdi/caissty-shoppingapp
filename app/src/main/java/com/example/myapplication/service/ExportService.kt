package com.example.myapplication.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.myapplication.model.Produit
import com.example.myapplication.db.VenteWithDetails
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class ExportService(private val context: Context) {

    fun exportToCSV(produits: List<Produit>) {
        val fileName = "Produits_${System.currentTimeMillis()}.csv"
        val csvHeader = "CodeBarre,Nom,PrixVente,PrixAchat,Stock,Categorie\n"
        val csvData = StringBuilder(csvHeader)
        
        produits.forEach { p ->
            csvData.append("${p.codeBarre},${p.nom},${p.prix},${p.prixAchat ?: 0.0},${p.stockActuel},${p.categorie}\n")
        }
        
        saveAndShareFile(fileName, csvData.toString())
    }

    fun exportSalesToCSV(ventes: List<VenteWithDetails>) {
        val fileName = "Ventes_${System.currentTimeMillis()}.csv"
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val csvHeader = "Date,Total,ModePaiement,Benefice,Articles\n"
        val csvData = StringBuilder(csvHeader)
        
        ventes.forEach { v ->
            val articles = v.details.joinToString(" | ") { "${it.quantite}x ${it.nomProduit}" }
            csvData.append("${dateFormat.format(Date(v.vente.timestamp))},${v.vente.total},${v.vente.modePaiement},${v.vente.beneficeTotal ?: 0.0},\"$articles\"\n")
        }
        
        saveAndShareFile(fileName, csvData.toString())
    }

    private fun saveAndShareFile(fileName: String, content: String) {
        try {
            val file = File(context.cacheDir, fileName)
            file.writeText(content)
            
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            context.startActivity(Intent.createChooser(intent, "Exporter avec...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Toast.makeText(context, "Erreur d'export : ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
