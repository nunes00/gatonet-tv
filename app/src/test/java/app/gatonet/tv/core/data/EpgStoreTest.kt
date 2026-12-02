package app.gatonet.tv.core.data

import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EpgStoreTest {

    @get:Rule val tmp = TemporaryFolder()

    private val index = EpgIndex(
        mapOf(
            "ESPN.br" to listOf(
                EpgProgramme("ESPN.br", "Futebol", "Ao vivo", 1_000, 2_000, "Esportes"),
                EpgProgramme("ESPN.br", "SportsCenter", null, 2_000, 3_000, null),
            ),
            "Globo.br" to listOf(EpgProgramme("Globo.br", "Jornal", null, 1_000, 1_500, null)),
        ),
    )

    @Test
    fun jsonRoundTrip() {
        assertEquals(index.byChannel, EpgJson.decode(EpgJson.encode(index)).byChannel)
    }

    @Test
    fun saveThenLoadFromAnotherInstance() = runBlocking {
        val file = File(tmp.root, "epg.json")
        EpgStore(file, Dispatchers.Unconfined).save(index)
        assertEquals(index.byChannel, EpgStore(file, Dispatchers.Unconfined).load().byChannel)
    }

    @Test
    fun missingOrCorruptFileLoadsEmpty() = runBlocking {
        val file = File(tmp.root, "epg.json")
        assertTrue(EpgStore(file, Dispatchers.Unconfined).load().isEmpty)
        file.writeText("[]garbage")
        assertTrue(EpgStore(file, Dispatchers.Unconfined).load().isEmpty)
    }
}
