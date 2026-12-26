package com.refire.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek

/** Haftanın bir günü seri açısından. [oran] o günkü hedefin ne kadarının dolduğu, 0 ile 1 arası. */
data class SeriGunu(val gun: DayOfWeek, val oran: Float, val kibritli: Boolean, val bugun: Boolean)

/** Yedi küçük alev: yanan gün tamam, kibritli gün kurtarılmış, halkalı gün bugün. */
@Composable
fun HaftaSeridi(gunler: List<SeriGunu>, modifier: Modifier = Modifier) {
    val adlar = stringArrayResource(R.array.days_short)
    val ozet = gunler.count { it.oran >= 1f }.let { pluralStringResource(R.plurals.streak_week, it, it) }
    Row(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = ozet },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        for (gun in gunler) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    val tamam = gun.oran >= 1f
                    if (gun.bugun && !tamam) {
                        CircularProgressIndicator(
                            progress = { gun.oran },
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 2.5.dp,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    if (gun.kibritli && !tamam) {
                        Icon(painterResource(R.drawable.ic_kibrit), null, Modifier.size(24.dp), tint = Color.Unspecified)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_bildirim),
                            contentDescription = null,
                            modifier = Modifier.size(if (tamam) 26.dp else 18.dp),
                            tint = if (tamam) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
                Text(
                    text = adlar[gun.gun.ordinal],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (gun.bugun) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
