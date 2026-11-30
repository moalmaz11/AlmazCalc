package com.moalmaz.almazcalc.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinPalette

sealed class DisplayNode {
    abstract val start: Int
    abstract val end: Int

    data class Seq(val items: List<DisplayNode>, override val start: Int, override val end: Int) : DisplayNode()
    data class Atom(val text: String, override val start: Int, override val end: Int, val isOperator: Boolean = false) : DisplayNode()
    data class Fraction(val num: Seq, val den: Seq, override val start: Int, override val end: Int) : DisplayNode()
    data class Radical(val index: Seq?, val body: Seq, val closed: Boolean, override val start: Int, override val end: Int) : DisplayNode()
    data class Power(val base: DisplayNode, val exp: Seq, val closed: Boolean, override val start: Int, override val end: Int) : DisplayNode()
    data class SubscriptCall(val funcLabel: String, val sub: Seq, val arg: Seq, val closed: Boolean, override val start: Int, override val end: Int) : DisplayNode()
    data class Abs(val body: Seq, val closed: Boolean, override val start: Int, override val end: Int) : DisplayNode()
    data class Parens(val body: Seq, val closed: Boolean, override val start: Int, override val end: Int) : DisplayNode()
    data class Calculus(val symbol: String, val expr: Seq, val lower: Seq, val upper: Seq?, val closed: Boolean, override val start: Int, override val end: Int) : DisplayNode()
}

private fun nodeOwnsEndCursor(node: DisplayNode): Boolean = when (node) {
    is DisplayNode.Power -> !node.closed && node.exp.end == node.end
    is DisplayNode.Radical -> !node.closed && node.body.end == node.end
    is DisplayNode.Parens -> !node.closed && node.body.end == node.end
    is DisplayNode.Abs -> !node.closed && node.body.end == node.end
    is DisplayNode.SubscriptCall -> !node.closed && node.arg.end == node.end
    is DisplayNode.Calculus -> !node.closed
    else -> false
}

private class DisplayAstParser(private val src: String) {

    fun parseRange(start: Int, end: Int): DisplayNode.Seq {
        val nodes = mutableListOf<DisplayNode>()
        var i = start

        while (i < end) {
            val ch = src[i]

            if (startsAt(i, end, "frac(")) {
                val open = i + 4
                val close = findClosingParen(open, end)
                val innerEnd = if (close != -1) close else end
                val args = splitTopLevelRanges(open + 1, innerEnd)
                val numRange = args.getOrElse(0) { (open + 1) to innerEnd }
                val denRange = args.getOrElse(1) { innerEnd to innerEnd }
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(DisplayNode.Fraction(parseRange(numRange.first, numRange.second), parseRange(denRange.first, denRange.second), i, nodeEnd))
                i = nodeEnd
                continue
            }

            if (startsAt(i, end, "√(") || startsAt(i, end, "∛(")) {
                val isCube = src[i] == '∛'
                val open = i + 1
                val close = findClosingParen(open, end)
                val innerEnd = if (close != -1) close else end
                val idxSeq = if (isCube) DisplayNode.Seq(listOf(DisplayNode.Atom("3", i, i + 1)), i, i + 1) else null
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(DisplayNode.Radical(idxSeq, parseRange(open + 1, innerEnd), close != -1, i, nodeEnd))
                i = nodeEnd
                continue
            }

            if (startsAt(i, end, "nthroot(")) {
                val open = i + 7
                val close = findClosingParen(open, end)
                val innerEnd = if (close != -1) close else end
                val args = splitTopLevelRanges(open + 1, innerEnd)
                val idxRange = args.getOrElse(0) { (open + 1) to innerEnd }
                val bodyRange = args.getOrElse(1) { innerEnd to innerEnd }
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(DisplayNode.Radical(parseRange(idxRange.first, idxRange.second), parseRange(bodyRange.first, bodyRange.second), close != -1, i, nodeEnd))
                i = nodeEnd
                continue
            }

            if (startsAt(i, end, "logb(")) {
                val open = i + 4
                val close = findClosingParen(open, end)
                val innerEnd = if (close != -1) close else end
                val args = splitTopLevelRanges(open + 1, innerEnd)
                val baseRange = args.getOrElse(0) { (open + 1) to innerEnd }
                val argRange = args.getOrElse(1) { innerEnd to innerEnd }
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(DisplayNode.SubscriptCall("log", parseRange(baseRange.first, baseRange.second), parseRange(argRange.first, argRange.second), close != -1, i, nodeEnd))
                i = nodeEnd
                continue
            }

            if (startsAt(i, end, "abs(")) {
                val open = i + 3
                val close = findClosingParen(open, end)
                val innerEnd = if (close != -1) close else end
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(DisplayNode.Abs(parseRange(open + 1, innerEnd), close != -1, i, nodeEnd))
                i = nodeEnd
                continue
            }

            if (startsAt(i, end, "∫(") || startsAt(i, end, "Σ(") || startsAt(i, end, "Π(")) {
                val sym = src[i].toString()
                val open = i + 1
                val close = findClosingParen(open, end)
                val innerEnd = if (close != -1) close else end
                val args = splitTopLevelRanges(open + 1, innerEnd)
                val exprRange = args.getOrElse(0) { (open + 1) to innerEnd }
                val lowRange = args.getOrElse(1) { innerEnd to innerEnd }
                val upRange = args.getOrNull(2)
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(
                    DisplayNode.Calculus(
                        sym, parseRange(exprRange.first, exprRange.second),
                        parseRange(lowRange.first, lowRange.second),
                        upRange?.let { parseRange(it.first, it.second) },
                        close != -1, i, nodeEnd
                    )
                )
                i = nodeEnd
                continue
            }

            if ((ch == '²' || ch == '³' || startsAt(i, end, "⁻¹")) && nodes.isNotEmpty()) {
                val isInv = startsAt(i, end, "⁻¹")
                val expText = when {
                    isInv -> "−1"
                    ch == '²' -> "2"
                    else -> "3"
                }
                val tokEnd = if (isInv) i + 2 else i + 1
                val prev = nodes.removeAt(nodes.lastIndex)
                val expSeq = DisplayNode.Seq(listOf(DisplayNode.Atom(expText, i, tokEnd)), i, tokEnd)
                // closed = true so cursor at tokEnd draws cleanly on the baseline AFTER the power!
                nodes.add(DisplayNode.Power(prev, expSeq, closed = true, start = prev.start, end = tokEnd))
                i = tokEnd
                continue
            }

            if (ch == '^' && nodes.isNotEmpty()) {
                val prev = nodes.removeAt(nodes.lastIndex)
                if (i + 1 < end && src[i + 1] == '(') {
                    val open = i + 1
                    val close = findClosingParen(open, end)
                    val innerEnd = if (close != -1) close else end
                    val nodeEnd = if (close != -1) close + 1 else end
                    nodes.add(DisplayNode.Power(prev, parseRange(open + 1, innerEnd), close != -1, prev.start, nodeEnd))
                    i = nodeEnd
                    continue
                } else if (i + 1 < end) {
                    var j = i + 1
                    if (j < end && (src[j] == '-' || src[j] == '−' || src[j] == '+')) j++
                    while (j < end && (src[j].isDigit() || src[j] == '.' || src[j] == 'x' || src[j] == 'π')) j++
                    if (j > i + 1) {
                        nodes.add(DisplayNode.Power(prev, parseRange(i + 1, j), closed = false, start = prev.start, end = j))
                        i = j
                        continue
                    } else {
                        nodes.add(DisplayNode.Power(prev, DisplayNode.Seq(emptyList(), i + 1, i + 1), closed = false, start = prev.start, end = i + 1))
                        i = i + 1
                        continue
                    }
                } else {
                    nodes.add(DisplayNode.Power(prev, DisplayNode.Seq(emptyList(), i + 1, i + 1), closed = false, start = prev.start, end = i + 1))
                    i = i + 1
                    continue
                }
            }

            if (ch == '(') {
                val close = findClosingParen(i, end)
                val innerEnd = if (close != -1) close else end
                val nodeEnd = if (close != -1) close + 1 else end
                nodes.add(DisplayNode.Parens(parseRange(i + 1, innerEnd), close != -1, i, nodeEnd))
                i = nodeEnd
                continue
            }

            val isOp = ch in setOf('+', '−', '-', '×', '÷', '=')
            nodes.add(DisplayNode.Atom(ch.toString(), i, i + 1, isOperator = isOp))
            i++
        }

        return DisplayNode.Seq(nodes, start, end)
    }

    private fun startsAt(pos: Int, end: Int, prefix: String): Boolean =
        pos + prefix.length <= end && src.regionMatches(pos, prefix, 0, prefix.length)

    private fun findClosingParen(openIdx: Int, end: Int): Int {
        var depth = 0
        for (k in openIdx until end) {
            if (src[k] == '(') depth++
            else if (src[k] == ')') {
                depth--
                if (depth == 0) return k
            }
        }
        return -1
    }

    private fun splitTopLevelRanges(start: Int, end: Int): List<Pair<Int, Int>> {
        val ranges = mutableListOf<Pair<Int, Int>>()
        var depth = 0
        var segStart = start
        for (k in start until end) {
            when (src[k]) {
                '(' -> depth++
                ')' -> depth--
                ',' -> if (depth == 0) { ranges.add(segStart to k); segStart = k + 1 }
            }
        }
        ranges.add(segStart to end)
        return ranges
    }
}

private fun Modifier.drawCaretOverlay(
    showLeft: Boolean,
    showRight: Boolean,
    color: Color,
    alpha: Float
): Modifier = if (!showLeft && !showRight) {
    this
} else {
    this.drawWithContent {
        drawContent()
        if (alpha > 0.05f) {
            val strokeW = 1.6.dp.toPx()
            val topY = size.height * 0.08f
            val bottomY = size.height * 0.92f
            val caretColor = color.copy(alpha = alpha)
            if (showLeft) {
                drawLine(
                    color = caretColor,
                    start = Offset(0f, topY),
                    end = Offset(0f, bottomY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            if (showRight) {
                drawLine(
                    color = caretColor,
                    start = Offset(size.width, topY),
                    end = Offset(size.width, bottomY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}


private fun computeDigitGroupBoundaries(expr: String): Set<Int> {
    val result = HashSet<Int>()
    var i = 0
    while (i < expr.length) {
        if (expr[i].isDigit()) {
            val start = i
            while (i < expr.length && expr[i].isDigit()) i++
            val end = i
            val isAfterDot = start > 0 && expr[start - 1] == '.'
            val len = end - start
            if (!isAfterDot && len >= 4) {
                var pos = end - 3
                while (pos > start) {
                    result.add(pos)
                    pos -= 3
                }
            }
        } else {
            i++
        }
    }
    return result
}

@Composable
fun NaturalMathExpression(
    expression: String,
    cursorIndex: Int,
    showCursor: Boolean,
    palette: CalculatorSkinPalette,
    baseFontSize: TextUnit = 25.sp,
    digitGrouping: Boolean = false,
    onCursorMove: (Int) -> Unit = {},
    onLongPress: () -> Unit = {}
) {
    val latestCursorMove by rememberUpdatedState(onCursorMove)
    val latestLongPress by rememberUpdatedState(onLongPress)
    val root = remember(expression) {
        DisplayAstParser(expression).parseRange(0, expression.length)
    }
    val groupBoundaries = remember(expression, digitGrouping) {
        if (digitGrouping) computeDigitGroupBoundaries(expression) else emptySet()
    }

    val blinkAlpha = if (showCursor) {
        val transition = rememberInfiniteTransition(label = "cursor_blink")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cursor_alpha"
        )
        alpha
    } else 0f

    if (expression.isEmpty()) {
        if (showCursor) {
            EmptyCaretAnchor(palette.cursorColor, baseFontSize, blinkAlpha)
        }
        return
    }

    RenderSeq(
        seq = root,
        cursorIndex = if (showCursor) cursorIndex else -1,
        blinkAlpha = blinkAlpha,
        palette = palette,
        fontSize = baseFontSize,
        depth = 0,
        groupBoundaries = groupBoundaries,
        onCursorMove = { latestCursorMove(it) },
        onLongPress = { latestLongPress() }
    )
}

@Composable
private fun RenderSeq(
    seq: DisplayNode.Seq,
    cursorIndex: Int,
    blinkAlpha: Float,
    palette: CalculatorSkinPalette,
    fontSize: TextUnit,
    depth: Int,
    groupBoundaries: Set<Int> = emptySet(),
    onCursorMove: (Int) -> Unit,
    onLongPress: () -> Unit,
    showPlaceholderIfEmpty: Boolean = false
) {
    val safeFontSize = (fontSize.value.coerceAtLeast(12f)).sp

    if (seq.items.isEmpty()) {
        val cursorHere = cursorIndex in seq.start..seq.end
        if (showPlaceholderIfEmpty) {
            Box(
                modifier = Modifier
                    .widthIn(min = (safeFontSize.value * 0.62f).dp)
                    .height((safeFontSize.value * 1.02f).dp)
                    .clip(RoundedCornerShape(3.dp))
                    .border(
                        width = if (cursorHere) 1.4.dp else 1.dp,
                        color = if (cursorHere) palette.cursorColor else palette.displaySecondaryText.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(3.dp)
                    )
                    .background(if (cursorHere) palette.parenHighlightBg else Color.Transparent)
                    .pointerInput(seq.start) {
                        detectTapGestures(
                            onTap = { onCursorMove(seq.start) },
                            onLongPress = { onLongPress() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (cursorHere) {
                    EmptyCaretAnchor(palette.cursorColor, (safeFontSize.value * 0.85f).sp, blinkAlpha)
                }
            }
        } else if (cursorHere) {
            EmptyCaretAnchor(palette.cursorColor, safeFontSize, blinkAlpha)
        }
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        seq.items.forEachIndexed { idx, node ->
            val showLeftCaret = idx == 0 && cursorIndex == seq.start
            val showRightCaret = !nodeOwnsEndCursor(node) && cursorIndex == node.end
            Box(
                modifier = Modifier.drawCaretOverlay(
                    showLeft = showLeftCaret,
                    showRight = showRightCaret,
                    color = palette.cursorColor,
                    alpha = blinkAlpha
                )
            ) {
                RenderNode(
                    node = node,
                    cursorIndex = cursorIndex,
                    blinkAlpha = blinkAlpha,
                    palette = palette,
                    fontSize = safeFontSize,
                    depth = depth,
                    groupBoundaries = groupBoundaries,
                    onCursorMove = onCursorMove,
                    onLongPress = onLongPress
                )
            }
        }
    }
}

@Composable
private fun RenderNode(
    node: DisplayNode,
    cursorIndex: Int,
    blinkAlpha: Float,
    palette: CalculatorSkinPalette,
    fontSize: TextUnit,
    depth: Int,
    groupBoundaries: Set<Int>,
    onCursorMove: (Int) -> Unit,
    onLongPress: () -> Unit
) {
    val textStyle = TextStyle(
        fontSize = fontSize,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        color = palette.displayPrimaryText,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    when (node) {
        is DisplayNode.Atom -> {
            val startPad = when {
                node.isOperator -> 2.5.dp
                node.start in groupBoundaries -> 4.5.dp
                else -> 0.5.dp
            }
            val endPad = if (node.isOperator) 2.5.dp else 0.5.dp
            Text(
                text = node.text,
                style = textStyle,
                modifier = Modifier
                    .pointerInput(node.start, node.end) {
                        detectTapGestures(
                            onTap = { offset ->
                                val target = if (offset.x < size.width / 2f) node.start else node.end
                                onCursorMove(target)
                            },
                            onLongPress = { onLongPress() }
                        )
                    }
                    .padding(start = startPad, end = endPad)
            )
        }

        is DisplayNode.Fraction -> {
            val childSize = (fontSize.value * if (depth == 0) 0.78f else 0.85f).coerceAtLeast(12f).sp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .pointerInput(node.num.end) {
                            detectTapGestures(
                                onTap = { onCursorMove(node.num.end) },
                                onLongPress = { onLongPress() }
                            )
                        }
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RenderSeq(
                        seq = node.num, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                        palette = palette, fontSize = childSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                        onCursorMove = onCursorMove, onLongPress = onLongPress,
                        showPlaceholderIfEmpty = true
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(min = 20.dp)
                        .height(1.8.dp)
                        .background(palette.displayPrimaryText)
                )
                Box(
                    modifier = Modifier
                        .pointerInput(node.den.end) {
                            detectTapGestures(
                                onTap = { onCursorMove(node.den.end) },
                                onLongPress = { onLongPress() }
                            )
                        }
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RenderSeq(
                        seq = node.den, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                        palette = palette, fontSize = childSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                        onCursorMove = onCursorMove, onLongPress = onLongPress,
                        showPlaceholderIfEmpty = true
                    )
                }
            }
        }

        is DisplayNode.Radical -> {
            val radicalColor = palette.displayPrimaryText
            val indexSize = (fontSize.value * 0.52f).coerceAtLeast(10f).sp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                if (node.index != null) {
                    Box(modifier = Modifier.align(Alignment.Top).padding(end = 1.dp, top = 1.dp)) {
                        RenderSeq(
                            seq = node.index, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                            palette = palette, fontSize = indexSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                            onCursorMove = onCursorMove, onLongPress = onLongPress,
                            showPlaceholderIfEmpty = true
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .drawBehind {
                            val strokeW = 1.7.dp.toPx()
                            val w = size.width
                            val h = size.height
                            val hookW = 12.dp.toPx()
                            val path = Path().apply {
                                moveTo(0f, h * 0.56f)
                                lineTo(hookW * 0.30f, h * 0.48f)
                                lineTo(hookW * 0.62f, h * 0.92f)
                                lineTo(hookW, strokeW)
                                lineTo(w, strokeW)
                            }
                            drawPath(
                                path = path,
                                color = radicalColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        .pointerInput(node.body.end) {
                            detectTapGestures(
                                onTap = { onCursorMove(node.body.end) },
                                onLongPress = { onLongPress() }
                            )
                        }
                        .padding(start = 15.dp, top = 4.dp, end = 4.dp, bottom = 1.dp)
                ) {
                    RenderSeq(
                        seq = node.body, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                        palette = palette, fontSize = fontSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                        onCursorMove = onCursorMove, onLongPress = onLongPress,
                        showPlaceholderIfEmpty = true
                    )
                }
            }
        }

        is DisplayNode.Power -> {
            val expSize = (fontSize.value * 0.64f).coerceAtLeast(11f).sp
            // For shorthand ² / ³ / ⁻¹ (closed=true & exp.end==node.end), suppress inner cursor at exp.end so only baseline caret draws
            val expCursor = if (node.closed && node.exp.end == node.end && cursorIndex == node.end) -1 else cursorIndex
            Row(verticalAlignment = Alignment.Top) {
                Box(modifier = Modifier.padding(top = (fontSize.value * 0.24f).dp)) {
                    RenderNode(
                        node = node.base, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                        palette = palette, fontSize = fontSize, depth = depth, groupBoundaries = groupBoundaries,
                        onCursorMove = onCursorMove, onLongPress = onLongPress
                    )
                }
                Box(
                    modifier = Modifier
                        .pointerInput(node.exp.end) {
                            detectTapGestures(
                                onTap = { onCursorMove(node.exp.end) },
                                onLongPress = { onLongPress() }
                            )
                        }
                        .padding(start = 1.dp)
                ) {
                    RenderSeq(
                        seq = node.exp, cursorIndex = expCursor, blinkAlpha = blinkAlpha,
                        palette = palette, fontSize = expSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                        onCursorMove = onCursorMove, onLongPress = onLongPress,
                        showPlaceholderIfEmpty = true
                    )
                }
            }
        }

        is DisplayNode.SubscriptCall -> {
            val subSize = (fontSize.value * 0.58f).coerceAtLeast(11f).sp
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(text = node.funcLabel, style = textStyle)
                    Box(
                        modifier = Modifier
                            .pointerInput(node.sub.end) {
                                detectTapGestures(
                                    onTap = { onCursorMove(node.sub.end) },
                                    onLongPress = { onLongPress() }
                                )
                            }
                            .padding(start = 1.dp, top = 6.dp)
                    ) {
                        RenderSeq(
                            seq = node.sub, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                            palette = palette, fontSize = subSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                            onCursorMove = onCursorMove, onLongPress = onLongPress,
                            showPlaceholderIfEmpty = true
                        )
                    }
                }
                Text(text = "(", style = textStyle)
                RenderSeq(
                    seq = node.arg, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                    palette = palette, fontSize = fontSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                    onCursorMove = onCursorMove, onLongPress = onLongPress,
                    showPlaceholderIfEmpty = true
                )
                Text(text = ")", style = textStyle)
            }
        }

        is DisplayNode.Abs -> {
            val barColor = palette.displayPrimaryText
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.pointerInput(node.body.end) {
                    detectTapGestures(
                        onTap = { onCursorMove(node.body.end) },
                        onLongPress = { onLongPress() }
                    )
                }
            ) {
                Box(Modifier.padding(horizontal = 2.dp).width(1.6.dp).height((fontSize.value * 1.1f).dp).background(barColor))
                RenderSeq(
                    seq = node.body, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                    palette = palette, fontSize = fontSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                    onCursorMove = onCursorMove, onLongPress = onLongPress,
                    showPlaceholderIfEmpty = true
                )
                Box(Modifier.padding(horizontal = 2.dp).width(1.6.dp).height((fontSize.value * 1.1f).dp).background(barColor))
            }
        }

        is DisplayNode.Parens -> {
            val isHighlighted = cursorIndex in node.start..node.end
            val parenBg = if (isHighlighted && node.closed) palette.parenHighlightBg else Color.Transparent
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 0.5.dp)) {
                Text(
                    text = "(",
                    style = textStyle,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(parenBg)
                        .pointerInput(node.start) {
                            detectTapGestures(
                                onTap = { onCursorMove(node.start + 1) },
                                onLongPress = { onLongPress() }
                            )
                        }
                )
                RenderSeq(
                    seq = node.body, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                    palette = palette, fontSize = fontSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                    onCursorMove = onCursorMove, onLongPress = onLongPress
                )
                if (node.closed) {
                    Text(
                        text = ")",
                        style = textStyle,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(parenBg)
                            .pointerInput(node.end) {
                                detectTapGestures(
                                    onTap = { onCursorMove(node.end) },
                                    onLongPress = { onLongPress() }
                                )
                            }
                    )
                }
            }
        }

        is DisplayNode.Calculus -> {
            val limSize = (fontSize.value * 0.52f).coerceAtLeast(10f).sp
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (node.upper != null) {
                        RenderSeq(
                            seq = node.upper, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                            palette = palette, fontSize = limSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                            onCursorMove = onCursorMove, onLongPress = onLongPress,
                            showPlaceholderIfEmpty = true
                        )
                    }
                    Text(text = node.symbol, style = textStyle.copy(fontSize = (fontSize.value * 1.25f).sp))
                    RenderSeq(
                        seq = node.lower, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                        palette = palette, fontSize = limSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                        onCursorMove = onCursorMove, onLongPress = onLongPress,
                        showPlaceholderIfEmpty = true
                    )
                }
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "(",
                    style = textStyle,
                    modifier = Modifier.pointerInput(node.expr.end) {
                        detectTapGestures(
                            onTap = { onCursorMove(node.expr.end) },
                            onLongPress = { onLongPress() }
                        )
                    }
                )
                RenderSeq(
                    seq = node.expr, cursorIndex = cursorIndex, blinkAlpha = blinkAlpha,
                    palette = palette, fontSize = fontSize, depth = depth + 1, groupBoundaries = groupBoundaries,
                    onCursorMove = onCursorMove, onLongPress = onLongPress,
                    showPlaceholderIfEmpty = true
                )
                Text(text = if (node.symbol == "∫") ")dx" else ")", style = textStyle)
            }
        }

        is DisplayNode.Seq -> RenderSeq(node, cursorIndex, blinkAlpha, palette, fontSize, depth, groupBoundaries, onCursorMove, onLongPress)
    }
}

@Composable
private fun EmptyCaretAnchor(color: Color, fontSize: TextUnit, alpha: Float) {
    Box(
        modifier = Modifier
            .width(2.dp)
            .height((fontSize.value * 0.92f).dp)
            .drawBehind {
                if (alpha > 0.05f) {
                    drawLine(
                        color = color.copy(alpha = alpha),
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
    )
}
