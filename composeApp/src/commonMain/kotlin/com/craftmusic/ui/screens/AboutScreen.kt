package com.craftmusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

object CraftAboutInfo {
    const val DEVELOPER_NAME = "AryanCraft"
    const val GITHUB_USERNAME = "iaryansingh9"
    const val GITHUB_PROFILE_URL = "https://github.com/iaryansingh9"
    const val GITHUB_REPO_URL = "https://github.com/iaryansingh9/Craft-Music"
    const val WEBSITE_URL = "https://iaryansingh9.github.io/Craft-Music/"
    const val AVATAR_URL = "https://avatars.githubusercontent.com/u/340897201?v=4"
}

@Composable
fun AboutScreen(
    onBackToSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    brandIcon: (@Composable (Modifier) -> Unit)? = null,
) {
    val palette = LocalCraftPalette.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackToSettings) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = palette.textPrimary,
                    )
                }
                if (brandIcon != null) {
                    brandIcon(Modifier.size(38.dp))
                    Spacer(Modifier.width(10.dp))
                } else {
                    Spacer(Modifier.width(6.dp))
                }
                SectionHeading(
                    title = "About Craft Music",
                    subtitle = "v1.0.1 • com.craftmusic.app",
                )
            }
        }

        // Developer Details
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Developer",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(palette.accentSoft)
                                .border(2.dp, palette.accent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "A",
                                color = palette.accent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                            )
                            AsyncImage(
                                model = CraftAboutInfo.AVATAR_URL,
                                contentDescription = CraftAboutInfo.DEVELOPER_NAME,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = CraftAboutInfo.DEVELOPER_NAME,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                            )
                            Text(
                                text = "@${CraftAboutInfo.GITHUB_USERNAME}",
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                            Text(
                                text = "GitHub Account • Public Repos: 2",
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        // Author Section (Strictly Author profile details only)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Author",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.bgElevated)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                            .clickable { onOpenUrl(CraftAboutInfo.GITHUB_PROFILE_URL) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = CraftAboutInfo.DEVELOPER_NAME,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                            )
                            Text(
                                text = "GitHub Profile: @${CraftAboutInfo.GITHUB_USERNAME}",
                                color = palette.textSecondary,
                                fontSize = 12.5.sp,
                            )
                            Text(
                                text = CraftAboutInfo.GITHUB_PROFILE_URL,
                                color = palette.accent,
                                fontSize = 12.sp,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open Author Profile",
                            tint = palette.accent,
                        )
                    }
                }
            }
        }

        // Separate Links Card (Website link & GitHub link distinct)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Official Website & GitHub",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )

                    // Website Link (Deployment website docs/index.html)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.bgElevated)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Craft Music Website", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text(
                            text = CraftAboutInfo.WEBSITE_URL,
                            color = palette.textSecondary,
                            fontSize = 12.5.sp,
                        )
                        Button(
                            onClick = { onOpenUrl(CraftAboutInfo.WEBSITE_URL) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Open Website",
                                color = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // Separate GitHub Link
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.bgElevated)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("GitHub Profile & Repository", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text(
                            text = "Profile: ${CraftAboutInfo.GITHUB_PROFILE_URL}",
                            color = palette.textSecondary,
                            fontSize = 12.5.sp,
                        )
                        Text(
                            text = "Repository: ${CraftAboutInfo.GITHUB_REPO_URL}",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenUrl(CraftAboutInfo.GITHUB_PROFILE_URL) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("GitHub Profile", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = { onOpenUrl(CraftAboutInfo.GITHUB_REPO_URL) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Source Repo", color = palette.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}
