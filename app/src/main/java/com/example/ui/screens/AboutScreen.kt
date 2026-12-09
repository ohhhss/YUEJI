package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.EditorialHairlineDivider

object YueJiProjectInfo {
    const val AUTHOR_NAME = "ohhhss"
    const val REPO_DISPLAY = "github.com/ohhhss/YUEJI"
    const val REPO_URL = "https://github.com/ohhhss/YUEJI"
    const val RELEASES_URL = "https://github.com/ohhhss/YUEJI/releases/latest"
    const val ISSUES_URL = "https://github.com/ohhhss/YUEJI/issues"
    const val AUTHOR_URL = "https://github.com/ohhhss"
}

private enum class AboutDocumentType(val title: String, val updatedLabel: String) {
    USER_AGREEMENT("用户协议", "生效与更新日期：2026 年 12 月"),
    PRIVACY_POLICY("隐私政策", "生效与更新日期：2026 年 12 月"),
    OPEN_SOURCE_CREDITS("开源许可与第三方库致谢", "开源地址：${YueJiProjectInfo.REPO_DISPLAY}")
}

private data class DocumentSection(
    val heading: String,
    val body: String
)

private data class OpenSourceLibraryCredit(
    val name: String,
    val license: String,
    val role: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeDocument by remember { mutableStateOf<AboutDocumentType?>(null) }

    fun openExternalLink(url: String) {
        val opened = launchSafeExternalUrl(context, url)
        if (!opened) {
            onShowMessage("未检测到可用浏览器，请手动访问：$url")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("about_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Brand Hero Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.yueji_app_icon_1796096389583),
                                    contentDescription = stringResource(R.string.app_name),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = "阅迹 · YueJi",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · 开源本地版",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }

                            EditorialHairlineDivider(modifier = Modifier.padding(top = 6.dp))

                            Text(
                                text = "独立制作与开源维护 · ${YueJiProjectInfo.AUTHOR_NAME}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Open-Source & Community Group
                item {
                    AboutGroupCard(header = stringResource(R.string.about_section_project)) {
                        AboutActionRow(
                            icon = Icons.Outlined.StarOutline,
                            title = stringResource(R.string.about_github_repo),
                            subtitle = "${YueJiProjectInfo.REPO_DISPLAY} · 欢迎点亮 Star 支持项目",
                            isExternal = true,
                            onClick = { openExternalLink(YueJiProjectInfo.REPO_URL) },
                            modifier = Modifier.testTag("about_github_repo")
                        )
                        EditorialHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        AboutActionRow(
                            icon = Icons.Outlined.SystemUpdateAlt,
                            title = stringResource(R.string.about_check_updates),
                            subtitle = "前往 GitHub Releases 查看最新版本（支持原位覆盖升级）",
                            isExternal = true,
                            onClick = { openExternalLink(YueJiProjectInfo.RELEASES_URL) },
                            modifier = Modifier.testTag("about_check_updates")
                        )
                        EditorialHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        AboutActionRow(
                            icon = Icons.Outlined.Feedback,
                            title = stringResource(R.string.about_feedback),
                            subtitle = "通过 GitHub Issues 提交使用反馈或功能建议",
                            isExternal = true,
                            onClick = { openExternalLink(YueJiProjectInfo.ISSUES_URL) },
                            modifier = Modifier.testTag("about_feedback_issues")
                        )
                        EditorialHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        AboutActionRow(
                            icon = Icons.Outlined.PersonOutline,
                            title = stringResource(R.string.about_author),
                            subtitle = "${YueJiProjectInfo.AUTHOR_NAME} · github.com/${YueJiProjectInfo.AUTHOR_NAME}",
                            isExternal = true,
                            onClick = { openExternalLink(YueJiProjectInfo.AUTHOR_URL) },
                            modifier = Modifier.testTag("about_author_profile")
                        )
                    }
                }

                // Legal & Open-Source Credits Group
                item {
                    AboutGroupCard(header = stringResource(R.string.about_section_legal)) {
                        AboutActionRow(
                            icon = Icons.Outlined.Gavel,
                            title = stringResource(R.string.about_user_agreement),
                            subtitle = "软件定位、用户数据归属与第三方接口免责说明",
                            isExternal = false,
                            onClick = { activeDocument = AboutDocumentType.USER_AGREEMENT },
                            modifier = Modifier.testTag("about_user_agreement")
                        )
                        EditorialHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        AboutActionRow(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.about_privacy_policy),
                            subtitle = "纯本地存储、零统计追踪与微信读书密钥加密保护说明",
                            isExternal = false,
                            onClick = { activeDocument = AboutDocumentType.PRIVACY_POLICY },
                            modifier = Modifier.testTag("about_privacy_policy")
                        )
                        EditorialHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        AboutActionRow(
                            icon = Icons.Outlined.Code,
                            title = stringResource(R.string.about_open_source_credits),
                            subtitle = "项目开源声明及所使用的第三方开源组件致谢",
                            isExternal = false,
                            onClick = { activeDocument = AboutDocumentType.OPEN_SOURCE_CREDITS },
                            modifier = Modifier.testTag("about_open_source_credits")
                        )
                    }
                }

                // Copyright Footer
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Copyright © 2026 ${YueJiProjectInfo.AUTHOR_NAME} · 阅迹（YueJi）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "本地优先 · 献给每一段值得记住的阅读旅程",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }

    val currentDoc = activeDocument
    if (currentDoc != null) {
        AboutDocumentSheet(
            documentType = currentDoc,
            onDismiss = { activeDocument = null }
        )
    }
}

@Composable
private fun AboutGroupCard(
    header: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = header,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isExternal: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(21.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (isExternal) Icons.Outlined.OpenInNew else Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutDocumentSheet(
    documentType: AboutDocumentType,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = documentType.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = documentType.updatedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("about_document_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel)
                    )
                }
            }

            EditorialHairlineDivider()

            when (documentType) {
                AboutDocumentType.USER_AGREEMENT -> {
                    userAgreementSections().forEach { section ->
                        DocumentSectionBlock(section)
                    }
                }
                AboutDocumentType.PRIVACY_POLICY -> {
                    privacyPolicySections().forEach { section ->
                        DocumentSectionBlock(section)
                    }
                }
                AboutDocumentType.OPEN_SOURCE_CREDITS -> {
                    DocumentSectionBlock(
                        DocumentSection(
                            heading = "关于本项目",
                            body = "「阅迹（YueJi）」由 ${YueJiProjectInfo.AUTHOR_NAME} 制作并公开发布于 GitHub（${YueJiProjectInfo.REPO_URL}）。欢迎通过 Star、Issue 与 Pull Request 参与改进；如需二次分发，请保留原作者署名与项目原始地址。"
                        )
                    )
                    Text(
                        text = "核心开源组件致谢",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    openSourceLibraryCredits().forEach { lib ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = lib.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = lib.license,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = lib.role,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DocumentSectionBlock(section: DocumentSection) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = section.heading,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = section.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun launchSafeExternalUrl(context: Context, url: String): Boolean {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun userAgreementSections(): List<DocumentSection> = listOf(
    DocumentSection(
        heading = "1. 软件定位与使用范围",
        body = "「阅迹（YueJi）」是一款面向个人的本地优先阅读记录、时间线追踪与金句管理工具。本应用不内置书城、不抓取亦不提供任何小说或图书正文内容，仅用于辅助用户整理个人阅读足迹。"
    ),
    DocumentSection(
        heading = "2. 用户内容归属与数据备份",
        body = "你在本应用中创建的全部书目信息、阅读评价、时间线、金句摘录与本地封面图片均归你本人所有，并存储于设备本地。虽然本应用提供数据库一致性保护与自动快照机制，但为防止设备丢失、损坏或主动卸载造成数据不可恢复，建议在更换手机或卸载前通过「书房 → 导出全量 ZIP」自行妥善留存备份。"
    ),
    DocumentSection(
        heading = "3. 第三方同步服务说明",
        body = "「微信读书一键同步」为完全可选功能。启用该功能时，本应用将使用你本人填入的个人 API Key 直连腾讯微信读书官方 Skill 接口拉取你的书架与笔记。使用该功能需遵守对应平台自身的服务条款；如第三方平台调整接口策略、限流或停止服务，本应用不对其可用性承担担保责任。"
    ),
    DocumentSection(
        heading = "4. 开源声明与免责条款",
        body = "本软件由 ${YueJiProjectInfo.AUTHOR_NAME} 制作并在 GitHub（${YueJiProjectInfo.REPO_URL}）公开提供，按「现状（AS IS）」分发，不附带任何明示或暗示的商业适用性担保。因不可抗力、系统环境差异或用户自行修改导出文件造成的数据异常，作者不承担赔偿责任。"
    )
)

private fun privacyPolicySections(): List<DocumentSection> = listOf(
    DocumentSection(
        heading = "1. 零账号、零云端上传、零追踪",
        body = "「阅迹（YueJi）」无需注册或登录账号，不设开发者后台服务器，不接入任何第三方广告 SDK 或用户行为分析统计工具，也不会收集你的设备标识符、位置信息或个人阅读记录。"
    ),
    DocumentSection(
        heading = "2. 本地存储与安全边界",
        body = "所有书目、评分、时间线、金句与封面图均保存在设备应用持久化沙盒目录中（SQLite WAL 数据库与本地封面目录），并已显式关闭 Android 系统默认云端自动备份，确保私密阅读记录不会在未经同意的情况下同步到云端。"
    ),
    DocumentSection(
        heading = "3. 网络请求与密钥保护",
        body = "本应用在日常离线记录过程中不会发起网络请求。仅当你手动点击「立即同步微信读书」时，才会通过 HTTPS 直连微信读书官方接口；或在「关于阅迹」页手动点击外部链接时由系统浏览器打开 GitHub 页面。你的微信读书 API Key 经 Android Keystore AES-256-GCM 加密后仅保存在本机，且绝不会写入 JSON 或 ZIP 导出备份文件中。"
    ),
    DocumentSection(
        heading = "4. 最小化权限原则",
        body = "本应用不申请读取手机全部相册或外部存储的宽泛权限。选用自定义封面采用系统零权限 Photo Picker，手动备份导出、导入恢复及外部目录绑定均通过系统安全文件选择器（SAF）完成，你始终完全掌控数据去向。"
    )
)

private fun openSourceLibraryCredits(): List<OpenSourceLibraryCredit> = listOf(
    OpenSourceLibraryCredit(
        name = "Kotlin & Kotlinx Coroutines",
        license = "Apache-2.0",
        role = "核心开发语言与结构化异步协程框架"
    ),
    OpenSourceLibraryCredit(
        name = "Jetpack Compose & Material Design 3",
        license = "Apache-2.0",
        role = "声明式界面渲染、宣纸主题体系与自适应布局"
    ),
    OpenSourceLibraryCredit(
        name = "AndroidX Room & DataStore",
        license = "Apache-2.0",
        role = "本地关系型数据库持久化与用户偏好存储"
    ),
    OpenSourceLibraryCredit(
        name = "AndroidX Navigation & Lifecycle",
        license = "Apache-2.0",
        role = "多页面路由栈管理与生命周期感知状态流"
    ),
    OpenSourceLibraryCredit(
        name = "Coil Compose",
        license = "Apache-2.0",
        role = "轻量高效的本地封面图片异步解码与缓存"
    ),
    OpenSourceLibraryCredit(
        name = "OkHttp",
        license = "Apache-2.0",
        role = "微信读书官方接口直连的安全 HTTPS 网络客户端"
    ),
    OpenSourceLibraryCredit(
        name = "Moshi",
        license = "Apache-2.0",
        role = "备份档案与同步数据的类型安全 JSON 序列化"
    )
)
