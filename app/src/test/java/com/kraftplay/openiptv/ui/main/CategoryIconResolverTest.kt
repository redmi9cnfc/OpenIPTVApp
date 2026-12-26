package com.kraftplay.openiptv.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsSoccer
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryIconResolverTest {

    @Test
    fun resolve_mapsThematicCategoriesAndFlagsWhenEnabled() {
        assertEquals(CategoryVisual.Vector(Icons.Default.Movie), CategoryIconResolver.resolve("Кино и сериалы"))
        assertEquals(CategoryVisual.Vector(Icons.Default.School), CategoryIconResolver.resolve("Познавательные"))
        assertEquals(CategoryVisual.Vector(Icons.Default.Newspaper), CategoryIconResolver.resolve("Новости"))
        assertEquals(CategoryVisual.Vector(Icons.Default.SportsSoccer), CategoryIconResolver.resolve("Спорт"))
        assertEquals(CategoryVisual.Flag("🇷🇺"), CategoryIconResolver.resolve("Россия"))
        assertEquals(CategoryVisual.Flag("🇩🇪"), CategoryIconResolver.resolve("DE: Entertainment"))
    }

    @Test
    fun resolve_returnsPlainFolderWhenDisabled() {
        assertEquals(
            CategoryVisual.Vector(Icons.Default.Folder),
            CategoryIconResolver.resolve("Кино", dynamicEnabled = false)
        )
        assertEquals(
            CategoryVisual.Vector(Icons.Default.Folder),
            CategoryIconResolver.resolve("Россия", dynamicEnabled = false)
        )
    }
}
