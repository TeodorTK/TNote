package ro.tnote.app.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.tnote.app.R
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.formula.SheetEvaluator

@Composable
fun TableBlock(block: Block, vm: EditorViewModel) {
    val cells = block.cells
    val cols = cells.maxOfOrNull { it.size } ?: 0
    val evaluator = remember(cells) { SheetEvaluator(cells) }
    var focusR by remember { mutableStateOf(-1) }
    var focusC by remember { mutableStateOf(-1) }
    val line = MaterialTheme.colorScheme.outline
    val headBg = MaterialTheme.colorScheme.surfaceVariant

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Row {
                Box(Modifier.width(28.dp).height(26.dp).background(headBg).border(BorderStroke(0.5.dp, line)))
                for (c in 0 until cols) {
                    Box(
                        Modifier.width(CELL_W).height(26.dp).background(headBg).border(BorderStroke(0.5.dp, line)),
                        contentAlignment = Alignment.Center,
                    ) { Text(SheetEvaluator.columnLabel(c), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            cells.forEachIndexed { r, row ->
                Row {
                    Box(
                        Modifier.width(28.dp).height(CELL_H).background(headBg).border(BorderStroke(0.5.dp, line)),
                        contentAlignment = Alignment.Center,
                    ) { Text("${r + 1}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    for (c in 0 until cols) {
                        Cell(
                            raw = row.getOrElse(c) { "" },
                            shown = evaluator.display(r, c),
                            onFocus = { focusR = r; focusC = c },
                            onChange = { vm.setCell(block.id, r, c, it) },
                        )
                    }
                }
            }
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            AssistChip(onClick = { vm.addRow(block.id) }, label = { Text(stringResource(R.string.table_row), fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Filled.Add, null) })
            AssistChip(onClick = { vm.addColumn(block.id) }, label = { Text(stringResource(R.string.table_col), fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Filled.Add, null) })
            AssistChip(
                onClick = { if (focusR >= 0) vm.removeRow(block.id, focusR) },
                label = { Text(stringResource(R.string.table_row), fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Remove, null) },
            )
            AssistChip(
                onClick = { if (focusC >= 0) vm.removeColumn(block.id, focusC) },
                label = { Text(stringResource(R.string.table_col), fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Remove, null) },
            )
            IconButton(onClick = { vm.deleteBlock(block.id) }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
        }
    }
}

private val CELL_W = 112.dp
private val CELL_H = 40.dp

@Composable
private fun Cell(raw: String, shown: String, onFocus: () -> Unit, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    var local by remember { mutableStateOf(raw) }
    LaunchedEffect(raw) { if (!focused) local = raw }
    val line = MaterialTheme.colorScheme.outline
    val isFormula = raw.startsWith("=")
    Box(
        Modifier.width(CELL_W).height(CELL_H).border(BorderStroke(0.5.dp, line)).padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = if (focused) local else if (isFormula) shown else raw,
            onValueChange = { if (focused) { local = it; onChange(it) } },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 14.sp,
                color = if (isFormula && !focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            },
        )
    }
}
