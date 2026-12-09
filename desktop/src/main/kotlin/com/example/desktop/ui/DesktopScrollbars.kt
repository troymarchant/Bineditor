package com.example.desktop.ui

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun desktopScrollbarStyle(): ScrollbarStyle {
  val outline = MaterialTheme.colorScheme.outline
  val accent = MaterialTheme.colorScheme.primary
  return ScrollbarStyle(
    minimalHeight = 28.dp,
    thickness = 10.dp,
    shape = RoundedCornerShape(5.dp),
    hoverDurationMillis = 300,
    unhoverColor = outline.copy(alpha = 0.72f),
    hoverColor = accent.copy(alpha = 0.90f),
  )
}

@Composable
fun DesktopVerticalScrollColumn(
  modifier: Modifier = Modifier,
  scrollState: ScrollState = rememberScrollState(),
  verticalArrangement: Arrangement.Vertical = Arrangement.Top,
  content: @Composable ColumnScope.() -> Unit,
) {
  Box(modifier = modifier) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(scrollState)
        .padding(end = 14.dp),
      verticalArrangement = verticalArrangement,
      content = content
    )
    VerticalScrollbar(
      adapter = rememberScrollbarAdapter(scrollState),
      style = desktopScrollbarStyle(),
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .fillMaxHeight()
        .padding(vertical = 2.dp, horizontal = 1.dp)
    )
  }
}

@Composable
fun DesktopBidirectionalScrollBox(
  modifier: Modifier = Modifier,
  verticalState: ScrollState = rememberScrollState(),
  horizontalState: ScrollState = rememberScrollState(),
  content: @Composable () -> Unit,
) {
  Box(modifier = modifier) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(verticalState)
        .horizontalScroll(horizontalState)
        .padding(end = 14.dp, bottom = 14.dp)
    ) {
      content()
    }
    VerticalScrollbar(
      adapter = rememberScrollbarAdapter(verticalState),
      style = desktopScrollbarStyle(),
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .fillMaxHeight()
        .padding(vertical = 2.dp, horizontal = 1.dp)
    )
    HorizontalScrollbar(
      adapter = rememberScrollbarAdapter(horizontalState),
      style = desktopScrollbarStyle(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(start = 2.dp, end = 14.dp, bottom = 1.dp)
    )
  }
}

@Composable
fun DesktopHorizontalScrollRow(
  modifier: Modifier = Modifier,
  scrollState: ScrollState = rememberScrollState(),
  horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(6.dp),
  verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
  content: @Composable RowScope.() -> Unit,
) {
  Column(modifier = modifier) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(scrollState)
        .padding(bottom = 4.dp),
      horizontalArrangement = horizontalArrangement,
      verticalAlignment = verticalAlignment,
      content = content
    )
    HorizontalScrollbar(
      adapter = rememberScrollbarAdapter(scrollState),
      style = desktopScrollbarStyle(),
      modifier = Modifier.fillMaxWidth()
    )
  }
}

@Composable
fun DesktopLazyColumnWithScrollbar(
  modifier: Modifier = Modifier,
  listState: LazyListState = rememberLazyListState(),
  verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(4.dp),
  content: LazyListScope.() -> Unit,
) {
  Box(modifier = modifier) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .padding(end = 14.dp),
      verticalArrangement = verticalArrangement,
      content = content
    )
    VerticalScrollbar(
      adapter = rememberScrollbarAdapter(listState),
      style = desktopScrollbarStyle(),
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .fillMaxHeight()
        .padding(vertical = 2.dp, horizontal = 1.dp)
    )
  }
}
