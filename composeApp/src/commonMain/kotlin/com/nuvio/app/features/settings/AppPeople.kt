package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.about_app_designer
import nuvio.composeapp.generated.resources.about_app_team
import org.jetbrains.compose.resources.stringResource

/** The people behind this app, shown at the top of About. A part left empty is not shown. */
internal object AppPeople {
    /** The designer's name as it should read on screen. */
    const val DESIGNER_NAME = "@Toomuchinformatiiion"

    /** The page the designer's row opens, starting with https:// */
    const val DESIGNER_LINK = "https://t.me/Toomuchinformatiiion"

    const val TEAM_NAME = "قروب المطانيخ"
    val TEAM_MEMBERS: List<String> = emptyList()

    val hasDesigner: Boolean get() = DESIGNER_NAME.isNotBlank() && DESIGNER_LINK.isNotBlank()
}

internal fun LazyListScope.appPeopleContent(isTablet: Boolean) {
    if (AppPeople.hasDesigner) {
        item {
            val uriHandler = LocalUriHandler.current
            SettingsSection(title = stringResource(Res.string.about_app_designer), isTablet = isTablet) {
                SettingsGroup(isTablet = isTablet) {
                    SettingsNavigationRow(
                        title = AppPeople.DESIGNER_NAME,
                        // Written out as well, for a television that has nothing to open it with.
                        description = AppPeople.DESIGNER_LINK.removePrefix("https://").removePrefix("www."),
                        icon = Icons.Default.Person,
                        isTablet = isTablet,
                        onClick = { runCatching { uriHandler.openUri(AppPeople.DESIGNER_LINK) } },
                    )
                }
            }
        }
    }
    if (AppPeople.TEAM_NAME.isNotBlank()) {
        item {
            SettingsSection(title = stringResource(Res.string.about_app_team), isTablet = isTablet) {
                SettingsGroup(isTablet = isTablet) {
                    (listOf(AppPeople.TEAM_NAME) + AppPeople.TEAM_MEMBERS).forEachIndexed { index, name ->
                        if (index > 0) SettingsGroupDivider(isTablet = isTablet)
                        Text(
                            text = name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 14.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
