package app.motonav

import app.motonav.tolls.Tolls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TollsTest {
    @Test fun matchesMainStation() {
        assertEquals(1.70, Tolls.match("Διόδια Ελευσίνας", true)!!.price!!, 1e-9)
    }

    @Test fun bridgeNotRio() {
        assertEquals(2.50, Tolls.match("Σταθμός Διοδίων Αντιρρίου", null)!!.price!!, 1e-9)
        assertEquals(1.90, Tolls.match("Διόδια Ρίου", true)!!.price!!, 1e-9)
    }

    @Test fun sideVsMain() {
        assertEquals(3.20, Tolls.match("Διόδια Θήβας", true)!!.price!!, 1e-9)
        assertEquals(1.25, Tolls.match("Διόδια Θήβας", false)!!.price!!, 1e-9)
    }

    @Test fun attikiByOperator() {
        assertEquals(1.25, Tolls.match("Κηφισίας Αττική Οδός", null)!!.price!!, 1e-9)
    }

    @Test fun egnatiaUnknownNotGuessed() {
        val st = Tolls.match("Διόδια Μαλγάρων", true)!!
        assertNull(st.price)
    }

    @Test fun parseMarksRampBooths() {
        val json = """{"elements":[
            {"type":"node","id":1,"lat":38.0,"lon":23.5,"tags":{"barrier":"toll_booth","name":"Διόδια Θήβας"}},
            {"type":"way","id":10,"nodes":[1,2],"tags":{"highway":"motorway_link"}}]}"""
        val b = Tolls.parse(json).single()
        assertEquals(false, b.main)
    }
}
