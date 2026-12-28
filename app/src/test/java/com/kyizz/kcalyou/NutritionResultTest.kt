package com.kyizz.kcalyou

import com.kyizz.kcalyou.data.ai.GeminiException
import com.kyizz.kcalyou.data.ai.NutritionResult
import com.kyizz.kcalyou.util.Greeting
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class NutritionResultTest {

    @Test
    fun parse_json_pur() {
        val r = NutritionResult.parse(
            """{"nom":"Omelette et pain complet","calories":320,"proteines":18,"lipides":15,"glucides":24}"""
        )
        assertEquals(NutritionResult("Omelette et pain complet", 320, 18, 15, 24), r)
    }

    @Test
    fun parse_retire_les_backticks_markdown() {
        val raw = "```json\n{\"nom\": \"pâtes bolognaise\", \"calories\": 650.6, \"proteines\": \"28\", \"lipides\": \"19,4 g\", \"glucides\": 88}\n```"
        val r = NutritionResult.parse(raw)
        assertEquals("Pâtes bolognaise", r.nom)
        assertEquals(651, r.calories)
        assertEquals(28, r.proteines)
        assertEquals(19, r.lipides)
        assertEquals(88, r.glucides)
    }

    @Test
    fun parse_texte_parasite_autour() {
        val r = NutritionResult.parse("Voici : {\"nom\":\"Pomme\",\"calories\":80,\"proteines\":0,\"lipides\":0,\"glucides\":21} bon appétit")
        assertEquals(80, r.calories)
    }

    @Test(expected = GeminiException.NotFood::class)
    fun parse_inconnu_leve_NotFood() {
        NutritionResult.parse("""{"nom":"INCONNU","calories":0,"proteines":0,"lipides":0,"glucides":0}""")
    }

    @Test(expected = GeminiException.InvalidResponse::class)
    fun parse_champ_manquant() {
        NutritionResult.parse("""{"nom":"Pomme","calories":80}""")
    }

    @Test(expected = GeminiException.InvalidResponse::class)
    fun parse_sans_json() {
        NutritionResult.parse("Désolé, je ne peux pas analyser cela.")
    }

    @Test
    fun parse_additionne_les_aliments() {
        val r = NutritionResult.parse(
            """{"aliments":[
              {"nom":"riz cuit","quantite_g":180,"calories":261,"proteines":5.2,"lipides":1.4,"glucides":57,"alcool":0},
              {"nom":"Poulet","quantite_g":130,"calories":200,"proteines":38.4,"lipides":5.2,"glucides":0}],
              "nom":"poulet riz"}"""
        )
        assertEquals(NutritionResult("Poulet riz", 461, 44, 7, 57, "Riz cuit 180 g · Poulet 130 g"), r)
    }

    @Test
    fun parse_calories_incoherentes_recalculees_mais_alcool_accepte() {
        // Huile : 10 g de lipides = 90 kcal, pas 400
        val huile = NutritionResult.parse(
            """{"aliments":[{"nom":"Huile","quantite_g":10,"calories":400,"proteines":0,"lipides":10,"glucides":0,"alcool":0}],"nom":"Huile"}"""
        )
        assertEquals(90, huile.calories)
        // Vin : l'essentiel de l'énergie vient de l'alcool, les 125 kcal sont justes
        val vin = NutritionResult.parse(
            """{"aliments":[{"nom":"Vin rouge","quantite_g":150,"calories":125,"proteines":0,"lipides":0,"glucides":4,"alcool":15.5}],"nom":"Vin"}"""
        )
        assertEquals(125, vin.calories)
    }

    @Test(expected = GeminiException.NotFood::class)
    fun parse_aliments_vides_inconnu() {
        NutritionResult.parse("""{"aliments":[],"nom":"INCONNU"}""")
    }

    @Test
    fun salutations_selon_heure() {
        assertEquals("Bonjour Hugo", Greeting.title("Hugo", LocalTime.of(8, 0)))
        assertEquals("Bon appétit Hugo", Greeting.title("Hugo", LocalTime.of(12, 30)))
        assertEquals("L'heure du goûter, Hugo", Greeting.title("Hugo", LocalTime.of(16, 15)))
        assertEquals("Bon appétit Hugo", Greeting.title("Hugo", LocalTime.of(20, 0)))
        assertEquals("Bien mangé, Hugo ?", Greeting.title("Hugo", LocalTime.of(22, 0)))
        assertEquals("Bonne nuit Hugo", Greeting.title("Hugo", LocalTime.of(2, 0)))
    }
}
