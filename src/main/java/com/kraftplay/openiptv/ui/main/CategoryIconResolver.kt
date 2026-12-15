package com.kraftplay.openiptv.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

sealed interface CategoryVisual {
    data class Vector(val icon: ImageVector) : CategoryVisual
    data class Flag(val emoji: String) : CategoryVisual
}

object CategoryIconResolver {

    private val FLAG_KEYWORDS: List<Pair<Regex, String>> = listOf(
        Regex("""\b(ru|rus|russia)\b|россия|российск|русск""") to "🇷🇺",
        Regex("""\b(ua|ukr|ukraine)\b|украин""") to "🇺🇦",
        Regex("""\b(by|blr|belarus)\b|беларус|белорус""") to "🇧🇾",
        Regex("""\b(kz|kaz|kazakhstan)\b|казахстан""") to "🇰🇿",
        Regex("""\b(us|usa)\b|сша|америк|america""") to "🇺🇸",
        Regex("""\b(uk|gb|england|britain)\b|великобритан|англия""") to "🇬🇧",
        Regex("""\b(de|ger|germany)\b|герман|немецк""") to "🇩🇪",
        Regex("""\b(fr|fra|france)\b|франц""") to "🇫🇷",
        Regex("""\b(tr|tur|turkey)\b|турц|турецк""") to "🇹🇷",
        Regex("""\b(it|ita|italy)\b|итал""") to "🇮🇹",
        Regex("""\b(es|esp|spain)\b|испан""") to "🇪🇸",
        Regex("""\b(pl|pol|poland)\b|польш|польск""") to "🇵🇱",
        Regex("""\b(am|arm|armenia)\b|армен""") to "🇦🇲",
        Regex("""\b(ge|geo|georgia)\b|грузи""") to "🇬🇪",
        Regex("""\b(az|aze|azerbaijan)\b|азербайджан""") to "🇦🇿",
        Regex("""\b(uz|uzb|uzbekistan)\b|узбекистан""") to "🇺🇿",
        Regex("""\b(md|mda|moldova)\b|молдов|молдав""") to "🇲🇩",
        Regex("""\b(il|isr|israel)\b|израил""") to "🇮🇱",
        Regex("""\b(ca|can|canada)\b|канад""") to "🇨🇦",
        Regex("""\b(br|bra|brazil)\b|бразил""") to "🇧🇷",
        Regex("""\b(in|ind|india)\b|инди""") to "🇮🇳",
        Regex("""\b(cn|chn|china)\b|кита""") to "🇨🇳",
        Regex("""\b(jp|jpn|japan)\b|япон""") to "🇯🇵",
        Regex("""\b(kr|kor|korea)\b|коре""") to "🇰🇷"
    )

    fun resolve(categoryTitle: String, dynamicEnabled: Boolean = true): CategoryVisual {
        when (categoryTitle) {
            "Favorites" -> return CategoryVisual.Vector(Icons.Default.Favorite)
            "Recent" -> return CategoryVisual.Vector(Icons.Default.History)
        }
        if (!dynamicEnabled) {
            return CategoryVisual.Vector(Icons.Default.Folder)
        }

        val lower = categoryTitle.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return CategoryVisual.Vector(Icons.Default.Folder)

        for ((pattern, flag) in FLAG_KEYWORDS) {
            if (pattern.containsMatchIn(lower)) {
                return CategoryVisual.Flag(flag)
            }
        }

        return CategoryVisual.Vector(
            when {
                lower == "all" || lower == "все" || lower == "все каналы" -> Icons.Default.Apps
                lower.contains("media station x") || lower == "msx" -> Icons.Default.Tv
                lower.contains("18+") || lower.contains("взрос") || lower.contains("adult") || lower.contains("xxx") || lower.contains("эротик") -> Icons.Default.Lock
                lower.contains("мульт") || lower.contains("детск") || lower.contains("kids") || lower.contains("child") || lower.contains("cartoon") || lower.contains("аниме") || lower.contains("anime") -> Icons.Default.ChildCare
                lower.contains("кино") || lower.contains("фильм") || lower.contains("movie") || lower.contains("cinema") || lower.contains("film") || lower.contains("сериал") || lower.contains("series") -> Icons.Default.Movie
                lower.contains("наук") || lower.contains("science") -> Icons.Default.Science
                lower.contains("путешеств") || lower.contains("travel") || lower.contains("мир ") -> Icons.Default.Public
                lower.contains("познав") || lower.contains("документ") || lower.contains("истори") || lower.contains("природ") || lower.contains("образован") || lower.contains("discovery") || lower.contains("docu") || lower.contains("educat") || lower.contains("history") || lower.contains("nature") -> Icons.Default.School
                lower.contains("новост") || lower.contains("news") || lower.contains("информ") -> Icons.Default.Newspaper
                lower.contains("спорт") || lower.contains("sport") || lower.contains("футбол") || lower.contains("football") || lower.contains("soccer") || lower.contains("хоккей") || lower.contains("hockey") || lower.contains("ufc") || lower.contains("mma") -> Icons.Default.SportsSoccer
                lower.contains("радио") || lower.contains("radio") -> Icons.Default.Radio
                lower.contains("музык") || lower.contains("music") || lower.contains("клип") || lower.contains("mtv") -> Icons.Default.MusicNote
                lower.contains("игр") || lower.contains("game") || lower.contains("gaming") || lower.contains("киберспорт") || lower.contains("esport") -> Icons.Default.SportsEsports
                lower.contains("кулинар") || lower.contains("еда") || lower.contains("food") || lower.contains("cook") -> Icons.Default.Restaurant
                lower.contains("развлек") || lower.contains("юмор") || lower.contains("комед") || lower.contains("шоу") || lower.contains("entertain") || lower.contains("comedy") -> Icons.Default.Celebration
                else -> Icons.Default.Folder
            }
        )
    }
}
