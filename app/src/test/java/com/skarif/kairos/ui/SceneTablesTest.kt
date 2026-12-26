package com.skarif.kairos.ui

import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.assertEquals
import org.junit.Test

/** The tables of scenes name each other's: whichever a phone needs first, none may come out empty. */
class SceneTablesTest {
    private val tables = listOf("LiveShadersKt" to "LIVE", "DayShadersKt" to "DAY")

    @Test fun noSceneIsMissingWhicheverTableLoadsFirst() {
        val path = System.getProperty("java.class.path")!!.split(File.pathSeparator).map { File(it).toURI().toURL() }.toTypedArray()
        for (order in listOf(tables, tables.reversed())) URLClassLoader(path, ClassLoader.getSystemClassLoader().parent).use { fresh ->
            for ((file, table) in order) {
                val of = Class.forName("com.skarif.kairos.ui.scenes.$file", true, fresh)
                val scenes = of.getMethod("get$table").invoke(null) as Map<*, *>
                assertEquals("empty in $table, with ${order[0].second} first", emptyList<Any?>(), scenes.filterValues { it == null }.keys.toList())
            }
        }
    }
}
