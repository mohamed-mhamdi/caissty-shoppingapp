package com.example.myapplication

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.db.*
import com.example.myapplication.repository.CashDay
import com.example.myapplication.repository.CommerceError
import com.example.myapplication.repository.CommerceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CommerceRepositoryTest {
    @Test fun cashAndCreditRemainConsistentThroughClosing() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = CommerceRepository(db)
            val day = CashDay.at()
            val client = repo.createClient("Ahmed Démo")
            db.produitDao().insertProduit(ProduitEntity("L1", "Lait", prix = 2.5, stockActuel = 5))
            val lines = listOf(VenteDetailEntity(venteId = 0, codeBarre = "L1", nomProduit = "Lait",
                quantite = 2, prixVenteUnitaire = 2.5, prixAchatUnitaire = null, sousTotal = 5.0))
            repo.saveSale(VenteEntity(total = 5.0, modePaiement = "CASH"), lines, true, null)
            val credit = VenteEntity(total = 5.0, modePaiement = "CREDIT")
            repo.saveSale(credit, lines, true, client)
            assertEquals(1, db.produitDao().getProduitByCode("L1")?.stockActuel)
            try {
                repo.saveSale(credit, lines, true, client)
                fail("Insufficient stock must prevent the sale")
            } catch (_: CommerceError) {}
            assertEquals(2, db.venteDao().getAllVentesWithDetails().first().size)
            assertEquals(5000L, repo.clients.first().single().balance)
            repo.repay(client, 3000)
            assertEquals(2000L, repo.clients.first().single().balance)
            repo.close(day, 20000, 27500, "Écart de monnaie")
            val closing = requireNotNull(repo.closing(day).first())
            assertEquals(28000L, closing.expected)
            assertEquals(-500L, closing.difference)
        } finally {
            db.close()
        }
    }
}
