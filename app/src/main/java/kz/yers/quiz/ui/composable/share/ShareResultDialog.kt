package kz.yers.quiz.ui.composable.share

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kz.yers.quiz.R
import kz.yers.quiz.model.AnswerMark
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.utils.ShareSource
import kz.yers.quiz.utils.buildScoreShareText
import kz.yers.quiz.utils.saveBitmapToCache
import kz.yers.quiz.utils.shareImage
import kz.yers.quiz.utils.shareText
import kz.yers.quiz.utils.storeLink

private const val SHARE_OUTPUT_PX = 1080

@Composable
fun ShareResultDialog(
    score: Int,
    isNewRecord: Boolean,
    modeTint: Color,
    modeDisplayName: String?,
    marks: List<AnswerMark>,
    isDaily: Boolean,
    onShared: (kind: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val captionText =
        stringResource(R.string.share_caption, score) + "\n" +
            storeLink(if (isDaily) ShareSource.DAILY else ShareSource.RESULT)
    val chooserTitle = stringResource(R.string.share_chooser_title)
    val layer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(QuizColors.ink)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            val buttonsAndSpacing = 190.dp
            val cardSize =
                minOf(maxWidth, maxHeight - buttonsAndSpacing).coerceAtMost(560.dp)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(cardSize)
                            .drawWithContent {
                                layer.record(
                                    size = IntSize(size.width.toInt(), size.height.toInt()),
                                ) { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            },
                ) {
                    // The picture is the same for everyone: a large system font would push its footer out.
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                        ResultShareCard(
                            score = score,
                            isNewRecord = isNewRecord,
                            modeTint = modeTint,
                            modeDisplayName = modeDisplayName,
                            marks = marks,
                            size = cardSize,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                MangaButton(
                    label = stringResource(R.string.share_as_image),
                    variant = MangaButtonVariant.Tint,
                    enabled = !sharing,
                    onClick = {
                        if (sharing) return@MangaButton
                        sharing = true
                        scope.launch {
                            val captured = layer.toImageBitmap().asAndroidBitmap()
                            val output =
                                withContext(Dispatchers.Default) {
                                    val side = minOf(captured.width, captured.height)
                                    val cropped =
                                        if (captured.width != captured.height) {
                                            val xOffset = (captured.width - side) / 2
                                            val yOffset = (captured.height - side) / 2
                                            Bitmap.createBitmap(captured, xOffset, yOffset, side, side)
                                        } else {
                                            captured
                                        }
                                    Bitmap.createScaledBitmap(
                                        cropped,
                                        SHARE_OUTPUT_PX,
                                        SHARE_OUTPUT_PX,
                                        true,
                                    )
                                }
                            val uri =
                                saveBitmapToCache(
                                    context = context,
                                    bitmap = output,
                                    fileName =
                                        "result_${output.width}x${output.height}_" +
                                            "${System.currentTimeMillis()}.png",
                                )
                            shareImage(
                                context = context,
                                uri = uri,
                                captionText = captionText,
                                chooserTitle = chooserTitle,
                            )
                            onShared("image")
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MangaButton(
                        label = stringResource(R.string.share_as_text),
                        variant = MangaButtonVariant.Ghost,
                        onClick = {
                            shareText(
                                context = context,
                                text =
                                    buildScoreShareText(
                                        score = score,
                                        marks = marks,
                                        isDaily = isDaily,
                                        modeName = modeDisplayName,
                                    ),
                                chooserTitle = chooserTitle,
                            )
                            onShared("text")
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    MangaButton(
                        label = stringResource(R.string.share_cancel),
                        variant = MangaButtonVariant.Ghost,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
