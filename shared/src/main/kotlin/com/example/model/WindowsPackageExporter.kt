package com.example.model

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class WindowsDownloadArtifact(
  val fileName: String,
  val mimeType: String,
  val bytes: ByteArray,
  val summary: String,
)

/**
 * Builds downloadable native Windows 10/11 v21.0 desktop program packages (.zip and standalone .bat/.ps1)
 * powered by built-in .NET Windows Forms + GDI+ (no external runtimes required on Windows).
 * Every workspace tab opens inside scrollable main views and in its own dedicated scrollable
 * full-screen window when clicked. Zero simulations — hardware diagnostics use live COM/OBDX Pro VT I/O.
 */
object WindowsPackageExporter {

  fun buildPowerShellDesktopAppScript(defaultBinFileName: String): String {
    val safeBin = defaultBinFileName.replace("\"", "").replace("'", "").ifBlank { "calibration.bin" }
    return $$"""
$ErrorActionPreference = "Stop"
try {
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.Security

[System.Windows.Forms.Application]::EnableVisualStyles()

$script:BinBytes = New-Object byte[] 0
$script:CurrentFile = ""
$script:WordMode = "8b"
$script:IsDarkMode = $true
$script:SelectedOffset = 0
$script:RangeLength = 4
$script:CurveZoom = 1.0
$script:TableUnit = "HEX"
$script:ActiveMainTab = "overview"
$script:TabWindows = @{}
$script:TabRefreshCallbacks = @{}
$script:ConnectedComPort = ""
$script:ObdxBanner = ""
$script:IsRefreshing = $false

$form = New-Object System.Windows.Forms.Form
$form.Text = "HexBin v21.0 - WinOLS ECU & Read/Write ECM Workbench (Windows 10/11 Desktop)"
$form.Size = New-Object System.Drawing.Size(1340, 820)
$form.MinimumSize = New-Object System.Drawing.Size(900, 600)
$form.StartPosition = "CenterScreen"
$form.AutoScroll = $true
$form.BackColor = [System.Drawing.Color]::FromArgb(15, 23, 42)
$form.ForeColor = [System.Drawing.Color]::FromArgb(226, 232, 240)

$toolbar = New-Object System.Windows.Forms.Panel
$toolbar.Dock = "Top"
$toolbar.Height = 56
$toolbar.AutoScroll = $true
$toolbar.BackColor = [System.Drawing.Color]::FromArgb(30, 41, 59)

$tabStrip = New-Object System.Windows.Forms.Panel
$tabStrip.Dock = "Top"
$tabStrip.Height = 52
$tabStrip.AutoScroll = $true
$tabStrip.BackColor = [System.Drawing.Color]::FromArgb(18, 28, 46)

function New-ToolBtn($text, $x, $y, $w, $bg) {
    $b = New-Object System.Windows.Forms.Button
    $b.Text = $text
    $b.Location = New-Object System.Drawing.Point($x, $y)
    $b.Size = New-Object System.Drawing.Size($w, 30)
    $b.FlatStyle = "Flat"
    $b.BackColor = $bg
    $b.ForeColor = [System.Drawing.Color]::Black
    $b.Font = New-Object System.Drawing.Font("Segoe UI", 8.5, [System.Drawing.FontStyle]::Bold)
    return $b
}

$btnOpen = New-ToolBtn "Open .BIN" 10 8 96 ([System.Drawing.Color]::FromArgb(34, 211, 238))
$btnSave = New-ToolBtn "Save .BIN" 112 8 96 ([System.Drawing.Color]::FromArgb(52, 211, 153))
$btnFixCrc = New-ToolBtn "Fix CRC32" 214 8 96 ([System.Drawing.Color]::FromArgb(251, 191, 36))
$btnExportCsv = New-ToolBtn "Export CSV" 316 8 96 ([System.Drawing.Color]::FromArgb(167, 139, 250))
$btnTheme = New-ToolBtn "Light Theme" 418 8 98 ([System.Drawing.Color]::FromArgb(226, 232, 240))

$lblWord = New-Object System.Windows.Forms.Label
$lblWord.Text = "Word:"
$lblWord.Location = New-Object System.Drawing.Point(524, 14)
$lblWord.Size = New-Object System.Drawing.Size(44, 20)

$cmbWord = New-Object System.Windows.Forms.ComboBox
$cmbWord.Location = New-Object System.Drawing.Point(570, 11)
$cmbWord.Size = New-Object System.Drawing.Size(118, 24)
$cmbWord.DropDownStyle = "DropDownList"
$null = $cmbWord.Items.AddRange(@("8-bit Unsigned", "16-bit LoHi", "16-bit HiLo"))
$cmbWord.SelectedIndex = 0

$lblInfo = New-Object System.Windows.Forms.Label
$lblInfo.Location = New-Object System.Drawing.Point(698, 14)
$lblInfo.Size = New-Object System.Drawing.Size(580, 20)
$lblInfo.Font = New-Object System.Drawing.Font("Consolas", 9)
$lblInfo.ForeColor = [System.Drawing.Color]::FromArgb(34, 211, 238)
$lblInfo.Text = "HexBin v21.0 Ready - Open a .BIN or Read/Write ECM via OBDX Pro VT / VCX Nano"

$toolbar.Controls.AddRange(@($btnOpen, $btnSave, $btnFixCrc, $btnExportCsv, $btnTheme, $lblWord, $cmbWord, $lblInfo))

$lblTabsTitle = New-Object System.Windows.Forms.Label
$lblTabsTitle.Text = "TABS (Main + Fullscreen Window):"
$lblTabsTitle.Location = New-Object System.Drawing.Point(10, 13)
$lblTabsTitle.Size = New-Object System.Drawing.Size(215, 20)
$lblTabsTitle.Font = New-Object System.Drawing.Font("Segoe UI", 8.5, [System.Drawing.FontStyle]::Bold)
$lblTabsTitle.ForeColor = [System.Drawing.Color]::FromArgb(52, 211, 153)

$tabOverviewBtn = New-ToolBtn "Overview & Stats" 230 7 128 ([System.Drawing.Color]::FromArgb(34, 211, 238))
$tabHexBtn = New-ToolBtn "Hex & ASCII" 364 7 104 ([System.Drawing.Color]::FromArgb(52, 211, 153))
$tabTableBtn = New-ToolBtn "2D Cal Table" 474 7 108 ([System.Drawing.Color]::FromArgb(56, 189, 248))
$tabCurveBtn = New-ToolBtn "2D Curve Plot" 588 7 112 ([System.Drawing.Color]::FromArgb(251, 191, 36))
$tabDepBtn = New-ToolBtn "Dependency Graph" 706 7 132 ([System.Drawing.Color]::FromArgb(192, 132, 252))
$tabStringsBtn = New-ToolBtn "Strings Extract" 844 7 116 ([System.Drawing.Color]::FromArgb(167, 139, 250))
$tabChecksumBtn = New-ToolBtn "Checksums & CSV" 966 7 128 ([System.Drawing.Color]::FromArgb(244, 114, 182))
$tabObdxBtn = New-ToolBtn "OBDX Diagnostics" 1100 7 148 ([System.Drawing.Color]::FromArgb(52, 211, 153))
$tabStrip.Controls.AddRange(@($lblTabsTitle, $tabOverviewBtn, $tabHexBtn, $tabTableBtn, $tabCurveBtn, $tabDepBtn, $tabStringsBtn, $tabChecksumBtn, $tabObdxBtn))

$statusBar = New-Object System.Windows.Forms.TextBox
$statusBar.Dock = "Bottom"
$statusBar.ReadOnly = $true
$statusBar.Multiline = $true
$statusBar.ScrollBars = "Both"
$statusBar.Height = 64
$statusBar.BackColor = [System.Drawing.Color]::FromArgb(2, 6, 23)
$statusBar.ForeColor = [System.Drawing.Color]::FromArgb(52, 211, 153)
$statusBar.Font = New-Object System.Drawing.Font("Consolas", 9)

# Right-side Scrollable Byte Range Translator Panel
$translatorPanel = New-Object System.Windows.Forms.Panel
$translatorPanel.Dock = "Right"
$translatorPanel.Width = 310
$translatorPanel.AutoScroll = $true
$translatorPanel.Padding = New-Object System.Windows.Forms.Padding(8)
$translatorPanel.BackColor = [System.Drawing.Color]::FromArgb(17, 24, 39)

$transTitle = New-Object System.Windows.Forms.Label
$transTitle.Text = "BYTE RANGE TRANSLATOR"
$transTitle.Dock = "Top"
$transTitle.Height = 24
$transTitle.Font = New-Object System.Drawing.Font("Segoe UI", 9.5, [System.Drawing.FontStyle]::Bold)
$transTitle.ForeColor = [System.Drawing.Color]::FromArgb(34, 211, 238)

$transControls = New-Object System.Windows.Forms.Panel
$transControls.Dock = "Top"
$transControls.Height = 68

$lblOff = New-Object System.Windows.Forms.Label
$lblOff.Text = "Offset (Hex):"
$lblOff.Location = New-Object System.Drawing.Point(0, 6)
$lblOff.Size = New-Object System.Drawing.Size(88, 18)

$txtOff = New-Object System.Windows.Forms.TextBox
$txtOff.Text = "0000"
$txtOff.Location = New-Object System.Drawing.Point(92, 3)
$txtOff.Size = New-Object System.Drawing.Size(72, 22)
$txtOff.Font = New-Object System.Drawing.Font("Consolas", 9)

$lblLen = New-Object System.Windows.Forms.Label
$lblLen.Text = "Len:"
$lblLen.Location = New-Object System.Drawing.Point(170, 6)
$lblLen.Size = New-Object System.Drawing.Size(32, 18)

$cmbLen = New-Object System.Windows.Forms.ComboBox
$cmbLen.Location = New-Object System.Drawing.Point(204, 3)
$cmbLen.Size = New-Object System.Drawing.Size(78, 22)
$cmbLen.DropDownStyle = "DropDownList"
$null = $cmbLen.Items.AddRange(@("1", "2", "4", "8", "16"))
$cmbLen.SelectedIndex = 2

$btnInspectApply = New-ToolBtn "Inspect & Write Byte:" 0 34 148 ([System.Drawing.Color]::FromArgb(34, 211, 238))
$txtWriteByte = New-Object System.Windows.Forms.TextBox
$txtWriteByte.Text = "00"
$txtWriteByte.Location = New-Object System.Drawing.Point(154, 37)
$txtWriteByte.Size = New-Object System.Drawing.Size(44, 22)
$txtWriteByte.Font = New-Object System.Drawing.Font("Consolas", 9.5)
$btnWriteByte = New-ToolBtn "Write" 204 34 78 ([System.Drawing.Color]::FromArgb(251, 191, 36))

$transControls.Controls.AddRange(@($lblOff, $txtOff, $lblLen, $cmbLen, $btnInspectApply, $txtWriteByte, $btnWriteByte))

$transBox = New-Object System.Windows.Forms.TextBox
$transBox.Dock = "Fill"
$transBox.Multiline = $true
$transBox.ReadOnly = $true
$transBox.ScrollBars = "Both"
$transBox.WordWrap = $false
$transBox.Font = New-Object System.Drawing.Font("Consolas", 9.5)
$transBox.BackColor = [System.Drawing.Color]::FromArgb(11, 17, 32)
$transBox.ForeColor = [System.Drawing.Color]::FromArgb(226, 232, 240)

$translatorPanel.Controls.AddRange(@($transBox, $transControls, $transTitle))

# Center Split Container with Scrollable Curve Panel + Scrollable Hex/Tab Host
$split = New-Object System.Windows.Forms.SplitContainer
$split.Dock = "Fill"
$split.Orientation = "Horizontal"
$split.SplitterDistance = 240

$curveScrollHost = New-Object System.Windows.Forms.Panel
$curveScrollHost.Dock = "Fill"
$curveScrollHost.AutoScroll = $true
$curveScrollHost.HorizontalScroll.Enabled = $true
$curveScrollHost.VerticalScroll.Enabled = $true
$curveScrollHost.BackColor = [System.Drawing.Color]::FromArgb(6, 10, 19)

$curveBox = New-Object System.Windows.Forms.PictureBox
$curveBox.Location = New-Object System.Drawing.Point(0, 0)
$curveBox.Size = New-Object System.Drawing.Size(960, 220)
$curveBox.SizeMode = [System.Windows.Forms.PictureBoxSizeMode]::Normal
$curveBox.BackColor = [System.Drawing.Color]::FromArgb(6, 10, 19)
$curveScrollHost.Controls.Add($curveBox)

$hexBox = New-Object System.Windows.Forms.TextBox
$hexBox.Dock = "Fill"
$hexBox.Multiline = $true
$hexBox.ScrollBars = "Both"
$hexBox.WordWrap = $false
$hexBox.ReadOnly = $true
$hexBox.BackColor = [System.Drawing.Color]::FromArgb(11, 17, 32)
$hexBox.ForeColor = [System.Drawing.Color]::FromArgb(226, 232, 240)
$hexBox.Font = New-Object System.Drawing.Font("Consolas", 10)

$split.Panel1.Controls.Add($curveScrollHost)
$split.Panel2.Controls.Add($hexBox)
$form.Controls.AddRange(@($split, $translatorPanel, $statusBar, $tabStrip, $toolbar))

function Compute-Crc32([byte[]]$bytes) {
    $crc = [uint32]0xFFFFFFFF
    foreach ($b in $bytes) {
        $crc = $crc -bxor $b
        for ($k = 0; $k -lt 8; $k++) {
            if (($crc -band 1) -ne 0) { $crc = ($crc -shr 1) -bxor [uint32]0xEDB88320 }
            else { $crc = $crc -shr 1 }
        }
    }
    return (-bnot $crc)
}

function Build-ByteTranslationText([byte[]]$bytes, [int]$offset, [int]$reqLen) {
    if ($bytes.Length -eq 0) { return "Load a .BIN file to inspect byte translations." }
    $off = [Math]::Max(0, [Math]::Min($offset, $bytes.Length - 1))
    $avail = [Math]::Min($reqLen, $bytes.Length - $off)
    $slice = New-Object byte[] $avail
    [Array]::Copy($bytes, $off, $slice, 0, $avail)
    $hexStr = ($slice | ForEach-Object { "{0:X2}" -f $_ }) -join " "
    $ascii = -join ($slice | ForEach-Object { if ($_ -ge 32 -and $_ -le 126) { [char]$_ } else { "." } })
    $utf8 = [System.Text.Encoding]::UTF8.GetString($slice)
    $u16le = if ($avail -ge 2) { [System.Text.Encoding]::Unicode.GetString($slice, 0, ($avail - ($avail % 2))) } else { "-" }

    $sb = New-Object System.Text.StringBuilder
    $null = $sb.AppendLine(("Offset: 0x{0:X4} .. 0x{1:X4} ({2} B)" -f $off, ($off + $avail - 1), $avail))
    $null = $sb.AppendLine("Hex:    $hexStr")
    $null = $sb.AppendLine("ASCII:  '$ascii'")
    $null = $sb.AppendLine("UTF-8:  '$utf8'")
    $null = $sb.AppendLine("UTF16:  '$u16le'")
    $null = $sb.AppendLine("------------------------------------")
    $b0 = $slice[0]
    $s8 = [sbyte]($(if ($b0 -gt 127) { $b0 - 256 } else { $b0 }))
    $bits = [Convert]::ToString($b0, 2).PadLeft(8, '0')
    $null = $sb.AppendLine("Int8 / UInt8 : $s8 / $b0")
    $null = $sb.AppendLine("Binary (B0)  : $bits")

    if ($avail -ge 2 -or $off + 2 -le $bytes.Length) {
        $p2 = New-Object byte[] 2
        [Array]::Copy($bytes, $off, $p2, 0, 2)
        $r2 = @($p2[1], $p2[0])
        $null = $sb.AppendLine("Int16  (LE)  : $([BitConverter]::ToInt16($p2, 0))")
        $null = $sb.AppendLine("UInt16 (LE)  : $([BitConverter]::ToUInt16($p2, 0))")
        $null = $sb.AppendLine("Int16  (BE)  : $([BitConverter]::ToInt16($r2, 0))")
        $null = $sb.AppendLine("UInt16 (BE)  : $([BitConverter]::ToUInt16($r2, 0))")
    }
    if ($off + 4 -le $bytes.Length) {
        $p4 = New-Object byte[] 4
        [Array]::Copy($bytes, $off, $p4, 0, 4)
        $r4 = @($p4[3], $p4[2], $p4[1], $p4[0])
        $null = $sb.AppendLine("Int32  (LE)  : $([BitConverter]::ToInt32($p4, 0))")
        $null = $sb.AppendLine("UInt32 (LE)  : $([BitConverter]::ToUInt32($p4, 0))")
        $null = $sb.AppendLine("Float32(LE)  : $([BitConverter]::ToSingle($p4, 0))")
        $null = $sb.AppendLine("Int32  (BE)  : $([BitConverter]::ToInt32($r4, 0))")
        $null = $sb.AppendLine("Float32(BE)  : $([BitConverter]::ToSingle($r4, 0))")
    }
    if ($off + 8 -le $bytes.Length) {
        $p8 = New-Object byte[] 8
        [Array]::Copy($bytes, $off, $p8, 0, 8)
        $null = $sb.AppendLine("Int64  (LE)  : $([BitConverter]::ToInt64($p8, 0))")
        $null = $sb.AppendLine("Float64(LE)  : $([BitConverter]::ToDouble($p8, 0))")
    }
    return $sb.ToString()
}

function Build-HexDumpText([byte[]]$bytes, [int]$maxBytes) {
    $sb = New-Object System.Text.StringBuilder
    $limit = [Math]::Min($bytes.Length, $maxBytes)
    for ($off = 0; $off -lt $limit; $off += 16) {
        $null = $sb.Append(("0x{0:X4}: " -f $off))
        $ascii = ""
        for ($i = 0; $i -lt 16; $i++) {
            if ($off + $i -lt $limit) {
                $v = $bytes[$off + $i]
                $null = $sb.Append(("{0:X2} " -f $v))
                if ($v -ge 32 -and $v -le 126) { $ascii += [char]$v } else { $ascii += "." }
            } else {
                $null = $sb.Append("   ")
            }
        }
        $null = $sb.AppendLine(" | $ascii")
    }
    if ($bytes.Length -gt $maxBytes) { $null = $sb.AppendLine("... ($($bytes.Length - $maxBytes) more bytes)") }
    return $sb.ToString()
}

function Build-StringsExtractText([byte[]]$bytes) {
    $sb = New-Object System.Text.StringBuilder
    $null = $sb.AppendLine("OFFSET      LEN   EXTRACTED ASCII STRING")
    $null = $sb.AppendLine("------------------------------------------------------------")
    $cur = ""
    $start = 0
    for ($i = 0; $i -lt $bytes.Length; $i++) {
        $b = $bytes[$i]
        if ($b -ge 32 -and $b -le 126) {
            if ($cur.Length -eq 0) { $start = $i }
            $cur += [char]$b
        } else {
            if ($cur.Length -ge 4) {
                $null = $sb.AppendLine(("0x{0:X6}    {1,3}   {2}" -f $start, $cur.Length, $cur))
            }
            $cur = ""
        }
    }
    if ($cur.Length -ge 4) {
        $null = $sb.AppendLine(("0x{0:X6}    {1,3}   {2}" -f $start, $cur.Length, $cur))
    }
    return $sb.ToString()
}

function Build-DependencyGraphText([byte[]]$bytes) {
    $sb = New-Object System.Text.StringBuilder
    $null = $sb.AppendLine("ECU PARAMETER DEPENDENCY FLOWCHART (HexBin v21.0)")
    $null = $sb.AppendLine("==========================================================")
    $null = $sb.AppendLine("[RPM / MAP Load Axis @ 0x00D0] ---> [Main VE Airflow Table @ 0x0040]")
    $null = $sb.AppendLine("[Main VE Airflow     @ 0x0040] ---> [Target AFR / Lambda   @ 0x0110]")
    $null = $sb.AppendLine("[Boost Target Map    @ 0x0430] ---> [High-Octane Spark     @ 0x01A0]")
    $null = $sb.AppendLine("[EGT Temp Threshold  @ 0x0384] ---> [Target AFR Enrichment @ 0x0110]")
    $null = $sb.AppendLine("[High-Octane Spark   @ 0x01A0] ---> [Delivered Torque Model@ 0x0470]")
    $null = $sb.AppendLine("")
    foreach ($off in @(0x0040, 0x00D0, 0x0110, 0x01A0, 0x0384, 0x0430, 0x0470)) {
        if ($off + 4 -le $bytes.Length) {
            $preview = "{0:X2} {1:X2} {2:X2} {3:X2}" -f $bytes[$off], $bytes[$off+1], $bytes[$off+2], $bytes[$off+3]
            $null = $sb.AppendLine(("Node 0x{0:X4} live bytes: $preview" -f $off))
        }
    }
    return $sb.ToString()
}

function Render-CurveBitmap([System.Windows.Forms.PictureBox]$targetBox, [double]$zoom = 1.0) {
    if ($script:BinBytes.Length -eq 0) { return }
    $bytes = $script:BinBytes
    $parent = $targetBox.Parent
    $baseW = if ($parent -ne $null) { [Math]::Max(600, $parent.ClientSize.Width - 24) } else { 900 }
    $baseH = if ($parent -ne $null) { [Math]::Max(200, $parent.ClientSize.Height - 24) } else { 220 }
    $w = [int]([Math]::Max(600, $baseW * $zoom))
    $h = [int]([Math]::Max(200, $baseH * [Math]::Min(2.0, $zoom)))
    $targetBox.Size = New-Object System.Drawing.Size($w, $h)
    $bmp = New-Object System.Drawing.Bitmap($w, $h)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $bgColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(6, 10, 19) } else { [System.Drawing.Color]::FromArgb(248, 250, 252) }
    $g.Clear($bgColor)

    $stepSize = if ($cmbWord.SelectedIndex -eq 0) { 1 } else { 2 }
    $vals = New-Object System.Collections.Generic.List[double]
    $maxPts = [Math]::Min(1024, [int]($bytes.Length / $stepSize))
    for ($p = 0; $p -lt $maxPts; $p++) {
        $idx = $p * $stepSize
        if ($stepSize -eq 1) { $vals.Add([double]$bytes[$idx]) }
        elseif ($cmbWord.SelectedIndex -eq 1) { $vals.Add([double]($bytes[$idx] -bor ($bytes[$idx + 1] -shl 8))) }
        else { $vals.Add([double](($bytes[$idx] -shl 8) -bor $bytes[$idx + 1])) }
    }
    if ($vals.Count -gt 1) {
        $minV = ($vals | Measure-Object -Minimum).Minimum
        $maxV = ($vals | Measure-Object -Maximum).Maximum
        $span = [Math]::Max(1.0, $maxV - $minV)
        $penColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(34, 211, 238) } else { [System.Drawing.Color]::FromArgb(2, 132, 199) }
        $pen = New-Object System.Drawing.Pen($penColor, 2)
        for ($p = 1; $p -lt $vals.Count; $p++) {
            $x1 = [float](($p - 1) * ($w - 24) / ($vals.Count - 1) + 12)
            $x2 = [float]($p * ($w - 24) / ($vals.Count - 1) + 12)
            $y1 = [float]($h - 18 - (($vals[$p - 1] - $minV) / $span) * ($h - 36))
            $y2 = [float]($h - 18 - (($vals[$p] - $minV) / $span) * ($h - 36))
            $g.DrawLine($pen, $x1, $y1, $x2, $y2)
        }
        $pen.Dispose()
    }
    $g.Dispose()
    $oldImg = $targetBox.Image
    $targetBox.Image = $bmp
    if ($oldImg -ne $null) { $oldImg.Dispose() }
}

function Populate-CalibrationGrid([System.Windows.Forms.DataGridView]$grid, [string]$unitMode) {
    $grid.Rows.Clear()
    $grid.Columns.Clear()
    $tableStart = ([Math]::Floor($script:SelectedOffset / 64)) * 64
    $colHeader = New-Object System.Windows.Forms.DataGridViewTextBoxColumn
    $colHeader.HeaderText = "ROW \\ COL"
    $colHeader.Width = 96
    $colHeader.ReadOnly = $true
    $null = $grid.Columns.Add($colHeader)
    for ($c = 0; $c -lt 8; $c++) {
        $col = New-Object System.Windows.Forms.DataGridViewTextBoxColumn
        $col.HeaderText = "Col $c"
        $col.Width = 88
        $null = $grid.Columns.Add($col)
    }
    for ($r = 0; $r -lt 8; $r++) {
        $rowVals = New-Object object[] 9
        $rowVals[0] = ("0x{0:X4}" -f ($tableStart + $r * 8))
        for ($c = 0; $c -lt 8; $c++) {
            $off = $tableStart + $r * 8 + $c
            $raw = if ($off -lt $script:BinBytes.Length) { [int]$script:BinBytes[$off] } else { 0 }
            $rowVals[$c + 1] = switch ($unitMode) {
                "DEC" { "$raw" }
                "TIMING" { ("{0:0.0} deg" -f (($raw * 0.5) - 64.0)) }
                "AFR" { ("{0:0.00} AFR" -f (10.0 + ($raw / 255.0) * 8.0)) }
                "VE" { ("{0:0.0}%" -f ($raw / 2.55)) }
                "BOOST" { ("{0:0.0} kPa" -f (90.0 + $raw * 0.8)) }
                default { ("0x{0:X2}" -f $raw) }
            }
        }
        $null = $grid.Rows.Add($rowVals)
    }
}

function Decode-Iso15031DtcList([string]$raw, [string]$expectedSidHex, [string]$statusKind) {
    $found = New-Object System.Collections.Generic.List[string]
    if ([string]::IsNullOrWhiteSpace($raw)) { return $found }
    $hexBytes = New-Object System.Collections.Generic.List[int]
    foreach ($tok in ($raw -split '\s+')) {
        $clean = $tok.Trim()
        if ($clean -match '^[0-9A-Fa-f]{2}$') {
            $hexBytes.Add([Convert]::ToInt32($clean, 16))
        } elseif ($clean -match '^([0-9A-Fa-f]{2})+$' -and $clean.Length -ge 4 -and $clean.Length -le 16) {
            for ($k = 0; $k -lt $clean.Length; $k += 2) {
                $hexBytes.Add([Convert]::ToInt32($clean.Substring($k, 2), 16))
            }
        }
    }
    $sidByte = [Convert]::ToInt32($expectedSidHex, 16)
    $startIdx = -1
    for ($idx = 0; $idx -lt $hexBytes.Count; $idx++) {
        if ($hexBytes[$idx] -eq $sidByte) { $startIdx = $idx + 1; break }
    }
    if ($startIdx -lt 0) { return $found }
    if ($expectedSidHex -eq "43" -and $startIdx -lt $hexBytes.Count -and (($hexBytes.Count - $startIdx) % 2 -eq 1)) {
        $startIdx++
    }
    $prefixes = @("P", "C", "B", "U")
    for ($j = $startIdx; $j + 1 -lt $hexBytes.Count; $j += 2) {
        $b1 = $hexBytes[$j]
        $b2 = $hexBytes[$j + 1]
        if ($b1 -eq 0 -and $b2 -eq 0) { continue }
        $sys = $prefixes[($b1 -shr 6) -band 0x03]
        $d2 = ($b1 -shr 4) -band 0x03
        $d3 = $b1 -band 0x0F
        $code = ("{0}{1}{2:X1}{3:X2}" -f $sys, $d2, $d3, $b2)
        if (-not $found.Contains("$code [$statusKind]")) {
            $found.Add("$code [$statusKind]")
        }
    }
    return $found
}

function Invoke-LiveObdxProbe([string]$preferredPort = "") {
    $log = New-Object System.Text.StringBuilder
    $null = $log.AppendLine("HexBin v21.0 OBDX Pro VT & VCX Nano Dedicated Diagnostics Workspace")
    $null = $log.AppendLine("Zero-Simulation Policy: Strictly real COM / ELM / OBDX Pro VT wire I/O.")
    $null = $log.AppendLine("========================================================================")

    $pnp = Get-CimInstance Win32_PnPEntity -ErrorAction SilentlyContinue | Where-Object {
        $_.Name -match "COM\d+" -and ($_.Name -match "OBDX|OBD|VCX|VXDIAG|ALLSCANNER|STM32|STMicroelectronics|FTDI|CP210|CH340|USB|Serial")
    }
    foreach ($dev in $pnp) {
        $null = $log.AppendLine("Detected Hardware: $($dev.Name) [$($dev.Manufacturer)]")
    }

    foreach ($regPath in @("HKLM:\SOFTWARE\PassThruSupport.04.04\*", "HKLM:\SOFTWARE\WOW6432Node\PassThruSupport.04.04\*")) {
        Get-ItemProperty -Path $regPath -ErrorAction SilentlyContinue | ForEach-Object {
            $null = $log.AppendLine("Detected J2534 PassThru: $($_.Name) [$($_.Vendor)] -> $($_.FunctionLibrary)")
        }
    }

    $ports = [System.IO.Ports.SerialPort]::GetPortNames() | Sort-Object -Unique
    if ($ports.Count -eq 0) {
        $null = $log.AppendLine("")
        $null = $log.AppendLine("STATUS: OFFLINE - No physical COM ports available on this Windows host.")
        $null = $log.AppendLine("Plug in OBDX Pro VT or VXDIAG VCX Nano via USB (or pair via Windows Bluetooth SPP), then retry.")
        return $log.ToString()
    }

    if ($preferredPort -and ($ports -contains $preferredPort)) {
        $ports = @($preferredPort) + ($ports | Where-Object { $_ -ne $preferredPort })
    }

    $verified = $false
    foreach ($portName in $ports) {
        $null = $log.AppendLine("")
        $null = $log.AppendLine("Probing $portName @ 115200 bps (ATZ / ATI / STIX)...")
        $sp = $null
        try {
            $sp = New-Object System.IO.Ports.SerialPort($portName, 115200, [System.IO.Ports.Parity]::None, 8, [System.IO.Ports.StopBits]::One)
            $sp.ReadTimeout = 800
            $sp.WriteTimeout = 800
            $sp.NewLine = "`r"
            $sp.Open()
            Start-Sleep -Milliseconds 120
            $null = $sp.ReadExisting()
            $sp.Write("ATE0`r"); Start-Sleep -Milliseconds 120; $null = $sp.ReadExisting()
            $sp.Write("ATI`r"); Start-Sleep -Milliseconds 180; $ati = ($sp.ReadExisting()).Trim()
            $sp.Write("STIX`r"); Start-Sleep -Milliseconds 180; $stix = ($sp.ReadExisting()).Trim()
            if ($ati -or $stix) {
                $script:ConnectedComPort = $portName
                $script:ObdxBanner = "$portName ($ati)"
                $null = $log.AppendLine("CONNECTED OBDX ADAPTER: $portName")
                $null = $log.AppendLine("  ATI  -> $ati")
                $null = $log.AppendLine("  STIX -> $stix")

                $sp.Write("0101`r"); Start-Sleep -Milliseconds 250; $m01 = ($sp.ReadExisting()).Trim()
                $sp.Write("03`r"); Start-Sleep -Milliseconds 260; $m03 = ($sp.ReadExisting()).Trim()
                $sp.Write("07`r"); Start-Sleep -Milliseconds 260; $m07 = ($sp.ReadExisting()).Trim()
                $sp.Write("0A`r"); Start-Sleep -Milliseconds 260; $m0a = ($sp.ReadExisting()).Trim()

                $dtcs = New-Object System.Collections.Generic.List[string]
                foreach ($d in (Decode-Iso15031DtcList $m03 "43" "Stored")) { $dtcs.Add($d) }
                foreach ($d in (Decode-Iso15031DtcList $m07 "47" "Pending")) { $dtcs.Add($d) }
                foreach ($d in (Decode-Iso15031DtcList $m0a "4A" "Permanent")) { $dtcs.Add($d) }

                $null = $log.AppendLine("")
                $null = $log.AppendLine("DECODED DIAGNOSTIC TROUBLE CODES ($($dtcs.Count) total):")
                if ($dtcs.Count -eq 0) {
                    $null = $log.AppendLine("  [CLEAR] 0 Stored / Pending / Permanent DTCs detected.")
                } else {
                    foreach ($entry in $dtcs) {
                        $null = $log.AppendLine("  [FAULT] $entry")
                    }
                }
                $null = $log.AppendLine("")
                $null = $log.AppendLine("RAW WIRE BUS FRAMES:")
                $null = $log.AppendLine("  TX> 0101 -> RX< $m01")
                $null = $log.AppendLine("  TX> 03   -> RX< $m03")
                $null = $log.AppendLine("  TX> 07   -> RX< $m07")
                $null = $log.AppendLine("  TX> 0A   -> RX< $m0a")
                $verified = $true
                break
            } else {
                $null = $log.AppendLine("  No ELM327 / OBDX handshake response on $portName.")
            }
        } catch {
            $null = $log.AppendLine("  Port error on ${portName}: $($_.Exception.Message)")
        } finally {
            if ($sp -ne $null -and $sp.IsOpen) { $sp.Close() }
            if ($sp -ne $null) { $sp.Dispose() }
        }
    }
    if (-not $verified) {
        $null = $log.AppendLine("")
        $null = $log.AppendLine("No live OBDX Pro VT hardware responded. No fake DTCs generated.")
    }
    return $log.ToString()
}

function Confirm-ClearAllDtcsSafetyDialog([string]$portLabel) {
    $msg = "WARNING: CLEAR ALL DIAGNOSTIC TROUBLE CODES (DTCs)`r`n`r`n" +
        "Target Interface: $portLabel`r`n" +
        "Commands: SAE J1979 Mode 04 + UDS 0x14FFFFFF ClearDiagnosticInformation`r`n`r`n" +
        "This action will:`r`n" +
        "  * Erase all Stored, Pending, and Permanent DTC records`r`n" +
        "  * Turn OFF the Check Engine Light (MIL)`r`n" +
        "  * Clear Mode 02 Freeze-Frame data`r`n" +
        "  * Reset all Emission Readiness Monitors to Incomplete`r`n`r`n" +
        "SAFETY REQUIREMENT: Verify Ignition is ON and Engine is OFF.`r`n`r`n" +
        "Proceed to Clear All DTCs now?"
    $res = [System.Windows.Forms.MessageBox]::Show(
        $msg,
        "HexBin v21.0 - Clear All DTCs Safety Confirmation",
        [System.Windows.Forms.MessageBoxButtons]::YesNo,
        [System.Windows.Forms.MessageBoxIcon]::Warning
    )
    return ($res -eq [System.Windows.Forms.DialogResult]::Yes)
}

function Invoke-LiveObdxClearDtcs([string]$preferredPort = "") {
    if ([string]::IsNullOrWhiteSpace($preferredPort)) {
        $null = Invoke-LiveObdxProbe ""
        $preferredPort = $script:ConnectedComPort
    }
    if ([string]::IsNullOrWhiteSpace($preferredPort)) {
        return "CLEAR ABORTED: No live OBDX Pro VT / COM port connected.`r`nConnect adapter and run Auto-Connect & Scan DTCs first."
    }

    $log = New-Object System.Text.StringBuilder
    $null = $log.AppendLine("EXECUTING SAE MODE 04 + UDS 0x14FFFFFF CLEAR DTC ON $preferredPort...")
    $sp = $null
    try {
        $sp = New-Object System.IO.Ports.SerialPort($preferredPort, 115200, [System.IO.Ports.Parity]::None, 8, [System.IO.Ports.StopBits]::One)
        $sp.ReadTimeout = 900
        $sp.WriteTimeout = 900
        $sp.NewLine = "`r"
        $sp.Open()
        Start-Sleep -Milliseconds 120
        $null = $sp.ReadExisting()
        $sp.Write("ATE0`r"); Start-Sleep -Milliseconds 120; $null = $sp.ReadExisting()
        $sp.Write("04`r"); Start-Sleep -Milliseconds 350; $m04 = ($sp.ReadExisting()).Trim()
        $sp.Write("14FFFFFF`r"); Start-Sleep -Milliseconds 350; $uds = ($sp.ReadExisting()).Trim()
        $null = $log.AppendLine("TX> 04       -> RX< $m04")
        $null = $log.AppendLine("TX> 14FFFFFF -> RX< $uds")
    } catch {
        $null = $log.AppendLine("ERROR during ClearDTC on ${preferredPort}: $($_.Exception.Message)")
    } finally {
        if ($sp -ne $null -and $sp.IsOpen) { $sp.Close() }
        if ($sp -ne $null) { $sp.Dispose() }
    }
    $null = $log.AppendLine("")
    $null = $log.AppendLine((Invoke-LiveObdxProbe $preferredPort))
    return $log.ToString()
}

function Open-FullScreenTabWindow($tabKey, $tabTitle) {
    if ($script:TabWindows.ContainsKey($tabKey)) {
        $existing = $script:TabWindows[$tabKey]
        if ($existing -ne $null -and -not $existing.IsDisposed) {
            if ($script:TabRefreshCallbacks.ContainsKey($tabKey)) {
                & $script:TabRefreshCallbacks[$tabKey]
            }
            $existing.WindowState = [System.Windows.Forms.FormWindowState]::Maximized
            $existing.Activate()
            $existing.BringToFront()
            return
        }
    }

    $tabForm = New-Object System.Windows.Forms.Form
    $tabForm.Text = "HexBin v21.0 Fullscreen - $tabTitle"
    $tabForm.FormBorderStyle = [System.Windows.Forms.FormBorderStyle]::None
    $tabForm.WindowState = [System.Windows.Forms.FormWindowState]::Maximized
    $tabForm.StartPosition = "Manual"
    $tabForm.KeyPreview = $true
    $tabForm.AutoScroll = $true
    $tabForm.BackColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(11, 17, 32) } else { [System.Drawing.Color]::FromArgb(243, 244, 246) }
    $tabForm.ForeColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(226, 232, 240) } else { [System.Drawing.Color]::FromArgb(15, 23, 42) }

    $fsHeader = New-Object System.Windows.Forms.Panel
    $fsHeader.Dock = "Top"
    $fsHeader.Height = 52
    $fsHeader.AutoScroll = $true
    $fsHeader.BackColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(30, 41, 59) } else { [System.Drawing.Color]::FromArgb(226, 232, 240) }

    $fsTitle = New-Object System.Windows.Forms.Label
    $fsTitle.Location = New-Object System.Drawing.Point(16, 15)
    $fsTitle.Size = New-Object System.Drawing.Size(760, 24)
    $fsTitle.Font = New-Object System.Drawing.Font("Segoe UI", 12, [System.Drawing.FontStyle]::Bold)
    $fsTitle.ForeColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(34, 211, 238) } else { [System.Drawing.Color]::FromArgb(2, 132, 199) }
    $fsTitle.Text = "HEXBIN v21.0 FULLSCREEN TAB  |  $tabTitle"

    $fsCloseBtn = New-Object System.Windows.Forms.Button
    $fsCloseBtn.Text = "Close Fullscreen (Esc)"
    $fsCloseBtn.Dock = "Right"
    $fsCloseBtn.Width = 195
    $fsCloseBtn.FlatStyle = "Flat"
    $fsCloseBtn.BackColor = [System.Drawing.Color]::FromArgb(251, 191, 36)
    $fsCloseBtn.ForeColor = [System.Drawing.Color]::Black
    $fsCloseBtn.Font = New-Object System.Drawing.Font("Segoe UI", 9.5, [System.Drawing.FontStyle]::Bold)
    $fsCloseBtn.Add_Click({ $tabForm.Close() })

    $fsHeader.Controls.AddRange(@($fsTitle, $fsCloseBtn))
    $tabForm.Controls.Add($fsHeader)

    $fsScrollHost = New-Object System.Windows.Forms.Panel
    $fsScrollHost.Dock = "Fill"
    $fsScrollHost.AutoScroll = $true
    $fsScrollHost.HorizontalScroll.Enabled = $true
    $fsScrollHost.VerticalScroll.Enabled = $true
    $tabForm.Controls.Add($fsScrollHost)
    $fsScrollHost.BringToFront()

    if ($tabKey -eq "curve") {
        $curveTools = New-Object System.Windows.Forms.Panel
        $curveTools.Dock = "Top"
        $curveTools.Height = 42
        $curveTools.AutoScroll = $true
        $btnZoomIn = New-ToolBtn "Zoom + (Scrollbars)" 12 6 150 ([System.Drawing.Color]::FromArgb(34, 211, 238))
        $btnZoomOut = New-ToolBtn "Zoom - (Reset)" 170 6 130 ([System.Drawing.Color]::FromArgb(226, 232, 240))
        $curveTools.Controls.AddRange(@($btnZoomIn, $btnZoomOut))

        $fsCurvePanel = New-Object System.Windows.Forms.Panel
        $fsCurvePanel.Dock = "Fill"
        $fsCurvePanel.AutoScroll = $true
        $fsCurvePanel.HorizontalScroll.Enabled = $true
        $fsCurvePanel.VerticalScroll.Enabled = $true

        $fsPic = New-Object System.Windows.Forms.PictureBox
        $fsPic.Location = New-Object System.Drawing.Point(0, 0)
        $fsPic.SizeMode = [System.Windows.Forms.PictureBoxSizeMode]::Normal
        $fsPic.BackColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(6, 10, 19) } else { [System.Drawing.Color]::FromArgb(248, 250, 252) }
        $fsCurvePanel.Controls.Add($fsPic)
        $fsScrollHost.Controls.AddRange(@($fsCurvePanel, $curveTools))

        $refreshAction = { Render-CurveBitmap $fsPic $script:CurveZoom }.GetNewClosure()
        $btnZoomIn.Add_Click({ $script:CurveZoom = [Math]::Min(4.0, $script:CurveZoom * 1.4); & $refreshAction }.GetNewClosure())
        $btnZoomOut.Add_Click({ $script:CurveZoom = [Math]::Max(1.0, $script:CurveZoom / 1.4); & $refreshAction }.GetNewClosure())
        $script:TabRefreshCallbacks[$tabKey] = $refreshAction
        $tabForm.Add_Shown($refreshAction)
        $tabForm.Add_Resize({ if ($tabForm.Visible -and -not $script:IsRefreshing) { $script:IsRefreshing = $true; try { & $refreshAction } finally { $script:IsRefreshing = $false } } }.GetNewClosure())
    } elseif ($tabKey -eq "table2d") {
        $tblTools = New-Object System.Windows.Forms.Panel
        $tblTools.Dock = "Top"
        $tblTools.Height = 44
        $tblTools.AutoScroll = $true
        $uHex = New-ToolBtn "Hex" 10 7 72 ([System.Drawing.Color]::FromArgb(34, 211, 238))
        $uDec = New-ToolBtn "Decimal" 88 7 82 ([System.Drawing.Color]::FromArgb(226, 232, 240))
        $uTim = New-ToolBtn "Timing deg" 176 7 96 ([System.Drawing.Color]::FromArgb(251, 191, 36))
        $uAfr = New-ToolBtn "AFR" 278 7 72 ([System.Drawing.Color]::FromArgb(52, 211, 153))
        $uVe = New-ToolBtn "VE %" 356 7 72 ([System.Drawing.Color]::FromArgb(167, 139, 250))
        $uBoost = New-ToolBtn "Boost kPa" 434 7 92 ([System.Drawing.Color]::FromArgb(244, 114, 182))
        $tblTools.Controls.AddRange(@($uHex, $uDec, $uTim, $uAfr, $uVe, $uBoost))

        $grid = New-Object System.Windows.Forms.DataGridView
        $grid.Dock = "Fill"
        $grid.ScrollBars = "Both"
        $grid.AllowUserToAddRows = $false
        $grid.BackgroundColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(11, 17, 32) } else { [System.Drawing.Color]::White }
        $grid.DefaultCellStyle.Font = New-Object System.Drawing.Font("Consolas", 10)
        $fsScrollHost.Controls.AddRange(@($grid, $tblTools))

        $refreshAction = { Populate-CalibrationGrid $grid $script:TableUnit }.GetNewClosure()
        $uHex.Add_Click({ $script:TableUnit = "HEX"; & $refreshAction }.GetNewClosure())
        $uDec.Add_Click({ $script:TableUnit = "DEC"; & $refreshAction }.GetNewClosure())
        $uTim.Add_Click({ $script:TableUnit = "TIMING"; & $refreshAction }.GetNewClosure())
        $uAfr.Add_Click({ $script:TableUnit = "AFR"; & $refreshAction }.GetNewClosure())
        $uVe.Add_Click({ $script:TableUnit = "VE"; & $refreshAction }.GetNewClosure())
        $uBoost.Add_Click({ $script:TableUnit = "BOOST"; & $refreshAction }.GetNewClosure())
        $script:TabRefreshCallbacks[$tabKey] = $refreshAction
        & $refreshAction
    } elseif ($tabKey -eq "obdx") {
        $obdTools = New-Object System.Windows.Forms.Panel
        $obdTools.Dock = "Top"
        $obdTools.Height = 48
        $obdTools.AutoScroll = $true
        $btnScanObdx = New-ToolBtn "Auto-Connect & Scan OBDX DTCs" 10 9 250 ([System.Drawing.Color]::FromArgb(52, 211, 153))
        $btnClearObdx = New-ToolBtn "Clear All DTCs (Mode 04)" 270 9 210 ([System.Drawing.Color]::FromArgb(244, 63, 94))
        $btnClearObdx.ForeColor = [System.Drawing.Color]::White
        $obdTools.Controls.AddRange(@($btnScanObdx, $btnClearObdx))

        $obdText = New-Object System.Windows.Forms.TextBox
        $obdText.Dock = "Fill"
        $obdText.Multiline = $true
        $obdText.ScrollBars = "Both"
        $obdText.WordWrap = $false
        $obdText.ReadOnly = $true
        $obdText.Font = New-Object System.Drawing.Font("Consolas", 11)
        $obdText.BackColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(11, 17, 32) } else { [System.Drawing.Color]::White }
        $obdText.ForeColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(226, 232, 240) } else { [System.Drawing.Color]::FromArgb(15, 23, 42) }
        $fsScrollHost.Controls.AddRange(@($obdText, $obdTools))

        $refreshAction = { $obdText.Text = Invoke-LiveObdxProbe $script:ConnectedComPort }.GetNewClosure()
        $btnScanObdx.Add_Click($refreshAction)
        $btnClearObdx.Add_Click({
            $portHint = if ($script:ConnectedComPort) { $script:ConnectedComPort } else { "Auto-Detect COM / OBDX Pro VT" }
            if (Confirm-ClearAllDtcsSafetyDialog $portHint) {
                $obdText.Text = Invoke-LiveObdxClearDtcs $script:ConnectedComPort
            }
        }.GetNewClosure())
        $script:TabRefreshCallbacks[$tabKey] = $refreshAction
        & $refreshAction
    } else {
        $fsText = New-Object System.Windows.Forms.TextBox
        $fsText.Dock = "Fill"
        $fsText.Multiline = $true
        $fsText.ScrollBars = "Both"
        $fsText.WordWrap = $false
        $fsText.ReadOnly = $true
        $fsText.Font = New-Object System.Drawing.Font("Consolas", 11)
        $fsText.BackColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(11, 17, 32) } else { [System.Drawing.Color]::White }
        $fsText.ForeColor = if ($script:IsDarkMode) { [System.Drawing.Color]::FromArgb(226, 232, 240) } else { [System.Drawing.Color]::FromArgb(15, 23, 42) }
        $fsScrollHost.Controls.Add($fsText)

        $refreshAction = {
            if ($script:BinBytes.Length -eq 0) {
                $fsText.Text = "No .BIN binary loaded yet. Use Open .BIN on the main toolbar."
                return
            }
            $b = $script:BinBytes
            $crc = Compute-Crc32 $b
            $md5 = ([System.BitConverter]::ToString(([System.Security.Cryptography.MD5]::Create()).ComputeHash($b))).Replace("-", "").ToLower()
            $sha = ([System.BitConverter]::ToString(([System.Security.Cryptography.SHA256]::Create()).ComputeHash($b))).Replace("-", "").ToLower()
            switch ($tabKey) {
                "overview" {
                    $fsText.Text = "HEXBIN v21.0 WORKSTATION - FULLSCREEN OVERVIEW`r`n================================================`r`nFile Path:   $($script:CurrentFile)`r`nSize Bytes:  $($b.Length) bytes`r`nCRC32-LE:    0x$($crc.ToString('X8'))`r`nMD5 Digest:  $md5`r`nSHA-256:     $sha`r`nWord Mode:   $($cmbWord.SelectedItem)`r`n`r`nByte Range Translator @ Selected Offset:`r`n" + (Build-ByteTranslationText $b $script:SelectedOffset $script:RangeLength) + "`r`n`r`nFirst 512 Bytes Preview:`r`n" + (Build-HexDumpText $b 512)
                }
                "hex" {
                    $fsText.Text = (Build-ByteTranslationText $b $script:SelectedOffset $script:RangeLength) + "`r`n`r`n" + (Build-HexDumpText $b 65536)
                }
                "depgraph" {
                    $fsText.Text = Build-DependencyGraphText $b
                }
                "strings" {
                    $fsText.Text = Build-StringsExtractText $b
                }
                "checksums" {
                    $sbCsv = New-Object System.Text.StringBuilder
                    $null = $sbCsv.AppendLine("INTEGRITY CHECKSUM SUMMARY")
                    $null = $sbCsv.AppendLine("CRC32:  0x$($crc.ToString('X8'))")
                    $null = $sbCsv.AppendLine("MD5:    $md5")
                    $null = $sbCsv.AppendLine("SHA256: $sha")
                    $null = $sbCsv.AppendLine("")
                    $null = $sbCsv.AppendLine("OFFSET,HEX,DECIMAL")
                    $previewMax = [Math]::Min($b.Length, 4096)
                    for ($idx = 0; $idx -lt $previewMax; $idx++) {
                        $null = $sbCsv.AppendLine(("0x{0:X4},0x{1:X2},{2}" -f $idx, $b[$idx], $b[$idx]))
                    }
                    $fsText.Text = $sbCsv.ToString()
                }
            }
        }.GetNewClosure()
        $script:TabRefreshCallbacks[$tabKey] = $refreshAction
        & $refreshAction
    }

    $tabForm.Add_KeyDown({
        param($sender, $e)
        if ($e.KeyCode -eq [System.Windows.Forms.Keys]::Escape) {
            $tabForm.Close()
        }
    })
    $tabForm.Add_FormClosed({
        $null = $script:TabWindows.Remove($tabKey)
        $null = $script:TabRefreshCallbacks.Remove($tabKey)
    }.GetNewClosure())

    $script:TabWindows[$tabKey] = $tabForm
    $tabForm.Show()
}

function Refresh-Views([bool]$IncludeHardwareProbe = $false) {
    if ($script:IsRefreshing) { return }
    $script:IsRefreshing = $true
    try {
        $parsedOff = 0
        $cleanOff = ($txtOff.Text.Trim() -replace '^0x', '')
        if ([int]::TryParse($cleanOff, [System.Globalization.NumberStyles]::HexNumber, [System.Globalization.CultureInfo]::InvariantCulture, [ref]$parsedOff)) {
            $script:SelectedOffset = [Math]::Max(0, $parsedOff)
        }
        $lenVal = 4
        if ([int]::TryParse($cmbLen.SelectedItem.ToString(), [ref]$lenVal)) {
            $script:RangeLength = $lenVal
        }

        if ($script:BinBytes.Length -eq 0) {
            $transBox.Text = "Open a .BIN file to inspect live Byte Translations."
            return
        }
        $bytes = $script:BinBytes
        if ($script:SelectedOffset -lt $bytes.Length) {
            $txtWriteByte.Text = ("{0:X2}" -f $bytes[$script:SelectedOffset])
        }
        $lblInfo.Text = "$([System.IO.Path]::GetFileName($script:CurrentFile)) ($($bytes.Length) B)"

        $md5 = ([System.BitConverter]::ToString(([System.Security.Cryptography.MD5]::Create()).ComputeHash($bytes))).Replace("-", "").ToLower()
        $sha = ([System.BitConverter]::ToString(([System.Security.Cryptography.SHA256]::Create()).ComputeHash($bytes))).Replace("-", "").ToLower()
        $crcVal = Compute-Crc32 $bytes
        $statusBar.Text = "File: $($script:CurrentFile) | Size: $($bytes.Length) bytes | CRC32: 0x$($crcVal.ToString('X8'))`r`nMD5: $md5 | SHA256: $sha"

        $transBox.Text = Build-ByteTranslationText $bytes $script:SelectedOffset $script:RangeLength
        $hexBox.Text = switch ($script:ActiveMainTab) {
            "strings" { Build-StringsExtractText $bytes }
            "depgraph" { Build-DependencyGraphText $bytes }
            default { Build-HexDumpText $bytes 8192 }
        }
        Render-CurveBitmap $curveBox $script:CurveZoom

        foreach ($entry in $script:TabRefreshCallbacks.GetEnumerator()) {
            if ($entry.Key -eq "obdx" -and -not $IncludeHardwareProbe) { continue }
            if ($entry.Value -ne $null) { & $entry.Value }
        }
    } finally {
        $script:IsRefreshing = $false
    }
}

$tabOverviewBtn.Add_Click({ $script:ActiveMainTab = "overview"; Refresh-Views; Open-FullScreenTabWindow "overview" "Overview & File Identity" })
$tabHexBtn.Add_Click({ $script:ActiveMainTab = "hex"; Refresh-Views; Open-FullScreenTabWindow "hex" "Hex, Diff & Byte Translator" })
$tabTableBtn.Add_Click({ $script:ActiveMainTab = "table2d"; Open-FullScreenTabWindow "table2d" "2D Calibration Table (8x8)" })
$tabCurveBtn.Add_Click({ $script:ActiveMainTab = "curve"; Open-FullScreenTabWindow "curve" "WinOLS 2D Curve Plotter" })
$tabDepBtn.Add_Click({ $script:ActiveMainTab = "depgraph"; Refresh-Views; Open-FullScreenTabWindow "depgraph" "ECU Dependency Graph" })
$tabStringsBtn.Add_Click({ $script:ActiveMainTab = "strings"; Refresh-Views; Open-FullScreenTabWindow "strings" "ASCII String Extractor" })
$tabChecksumBtn.Add_Click({ $script:ActiveMainTab = "checksums"; Refresh-Views; Open-FullScreenTabWindow "checksums" "Checksums & CSV Inspector" })
$tabObdxBtn.Add_Click({ $script:ActiveMainTab = "obdx"; Open-FullScreenTabWindow "obdx" "Live OBD-II & OBDX Pro VT (COM Serial)" })

$btnInspectApply.Add_Click({ Refresh-Views })
$cmbLen.Add_SelectedIndexChanged({ Refresh-Views })
$btnWriteByte.Add_Click({
    if ($script:BinBytes.Length -eq 0) { return }
    Refresh-Views
    $bVal = 0
    $cleanByte = ($txtWriteByte.Text.Trim() -replace '^0x', '')
    if ([int]::TryParse($cleanByte, [System.Globalization.NumberStyles]::HexNumber, [System.Globalization.CultureInfo]::InvariantCulture, [ref]$bVal)) {
        if ($script:SelectedOffset -lt $script:BinBytes.Length) {
            $script:BinBytes[$script:SelectedOffset] = [byte]($bVal -band 0xFF)
            Refresh-Views
        }
    }
})

$btnOpen.Add_Click({
    $dlg = New-Object System.Windows.Forms.OpenFileDialog
    $dlg.Filter = "ECU Binary (*.bin;*.hpt;*.ori)|*.bin;*.hpt;*.ori|All Files (*.*)|*.*"
    if ($dlg.ShowDialog() -eq "OK") {
        $script:CurrentFile = $dlg.FileName
        $script:BinBytes = [System.IO.File]::ReadAllBytes($dlg.FileName)
        Refresh-Views
    }
})

$btnSave.Add_Click({
    if ($script:BinBytes.Length -eq 0) { return }
    $dlg = New-Object System.Windows.Forms.SaveFileDialog
    $dlg.FileName = if ($script:CurrentFile) { [System.IO.Path]::GetFileName($script:CurrentFile) } else { "calibration_out.bin" }
    if ($dlg.ShowDialog() -eq "OK") {
        [System.IO.File]::WriteAllBytes($dlg.FileName, $script:BinBytes)
        [System.Windows.Forms.MessageBox]::Show("Saved $($script:BinBytes.Length) bytes to $($dlg.FileName)", "HexBin v21.0 Windows")
    }
})

$btnFixCrc.Add_Click({
    if ($script:BinBytes.Length -lt 8) { return }
    $bodyLen = $script:BinBytes.Length - 4
    $slice = New-Object byte[] $bodyLen
    [Array]::Copy($script:BinBytes, 0, $slice, 0, $bodyLen)
    $crc = Compute-Crc32 $slice
    $crcBytes = [BitConverter]::GetBytes([uint32]$crc)
    [Array]::Copy($crcBytes, 0, $script:BinBytes, $bodyLen, 4)
    Refresh-Views
    [System.Windows.Forms.MessageBox]::Show("Repaired trailing CRC32-LE (0x$($crc.ToString('X8')))", "HexBin v21.0 Checksum")
})

$btnExportCsv.Add_Click({
    if ($script:BinBytes.Length -eq 0) { return }
    $dlg = New-Object System.Windows.Forms.SaveFileDialog
    $dlg.FileName = "hexbin_table_export.csv"
    $dlg.Filter = "CSV File (*.csv)|*.csv"
    if ($dlg.ShowDialog() -eq "OK") {
        $sb = New-Object System.Text.StringBuilder
        $null = $sb.AppendLine("Offset,Hex,Dec")
        for ($i = 0; $i -lt $script:BinBytes.Length; $i++) {
            $null = $sb.AppendLine(("0x{0:X4},0x{1:X2},{2}" -f $i, $script:BinBytes[$i], $script:BinBytes[$i]))
        }
        [System.IO.File]::WriteAllText($dlg.FileName, $sb.ToString())
        [System.Windows.Forms.MessageBox]::Show("Exported CSV to $($dlg.FileName)", "HexBin v21.0 Windows")
    }
})

$btnTheme.Add_Click({
    $script:IsDarkMode = -not $script:IsDarkMode
    if ($script:IsDarkMode) {
        $form.BackColor = [System.Drawing.Color]::FromArgb(15, 23, 42)
        $form.ForeColor = [System.Drawing.Color]::FromArgb(226, 232, 240)
        $toolbar.BackColor = [System.Drawing.Color]::FromArgb(30, 41, 59)
        $tabStrip.BackColor = [System.Drawing.Color]::FromArgb(18, 28, 46)
        $translatorPanel.BackColor = [System.Drawing.Color]::FromArgb(17, 24, 39)
        $transBox.BackColor = [System.Drawing.Color]::FromArgb(11, 17, 32)
        $transBox.ForeColor = [System.Drawing.Color]::FromArgb(226, 232, 240)
        $statusBar.BackColor = [System.Drawing.Color]::FromArgb(2, 6, 23)
        $statusBar.ForeColor = [System.Drawing.Color]::FromArgb(52, 211, 153)
        $curveScrollHost.BackColor = [System.Drawing.Color]::FromArgb(6, 10, 19)
        $curveBox.BackColor = [System.Drawing.Color]::FromArgb(6, 10, 19)
        $hexBox.BackColor = [System.Drawing.Color]::FromArgb(11, 17, 32)
        $hexBox.ForeColor = [System.Drawing.Color]::FromArgb(226, 232, 240)
        $lblInfo.ForeColor = [System.Drawing.Color]::FromArgb(34, 211, 238)
        $btnTheme.Text = "Light Theme"
    } else {
        $form.BackColor = [System.Drawing.Color]::FromArgb(243, 244, 246)
        $form.ForeColor = [System.Drawing.Color]::FromArgb(15, 23, 42)
        $toolbar.BackColor = [System.Drawing.Color]::FromArgb(226, 232, 240)
        $tabStrip.BackColor = [System.Drawing.Color]::FromArgb(203, 213, 225)
        $translatorPanel.BackColor = [System.Drawing.Color]::FromArgb(241, 245, 249)
        $transBox.BackColor = [System.Drawing.Color]::White
        $transBox.ForeColor = [System.Drawing.Color]::FromArgb(15, 23, 42)
        $statusBar.BackColor = [System.Drawing.Color]::FromArgb(255, 255, 255)
        $statusBar.ForeColor = [System.Drawing.Color]::FromArgb(5, 150, 105)
        $curveScrollHost.BackColor = [System.Drawing.Color]::FromArgb(248, 250, 252)
        $curveBox.BackColor = [System.Drawing.Color]::FromArgb(248, 250, 252)
        $hexBox.BackColor = [System.Drawing.Color]::FromArgb(255, 255, 255)
        $hexBox.ForeColor = [System.Drawing.Color]::FromArgb(15, 23, 42)
        $lblInfo.ForeColor = [System.Drawing.Color]::FromArgb(2, 132, 199)
        $btnTheme.Text = "Dark Theme"
    }
    Refresh-Views
})

$cmbWord.Add_SelectedIndexChanged({ Refresh-Views })
$form.Add_Resize({ if ($form.Visible) { Refresh-Views } })

$autoBin = Join-Path $PSScriptRoot "__DEFAULT_BIN__"
if (Test-Path $autoBin) {
    $script:CurrentFile = $autoBin
    $script:BinBytes = [System.IO.File]::ReadAllBytes($autoBin)
    $form.Add_Shown({ Refresh-Views })
}

[System.Windows.Forms.Application]::Run($form)
} catch {
    $errText = "HexBin Windows Script Crash`r`n$($_.Exception.GetType().FullName): $($_.Exception.Message)`r`nLine: $($_.InvocationInfo.ScriptLineNumber)`r`n$($_.ScriptStackTrace)"
    try {
        $dir = Join-Path $env:LOCALAPPDATA "HexBin"
        if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
        $logFile = Join-Path $dir "ps_crash.log"
        [System.IO.File]::WriteAllText($logFile, $errText)
        $errText += "`r`n`r`nSaved log: $logFile"
    } catch {}
    try {
        Add-Type -AssemblyName System.Windows.Forms
        [System.Windows.Forms.MessageBox]::Show($errText, "HexBin Windows Startup Error", [System.Windows.Forms.MessageBoxButtons]::OK, [System.Windows.Forms.MessageBoxIcon]::Error) | Out-Null
    } catch {
        [Console]::Error.WriteLine($errText)
    }
    exit 1
}
""".replace("__DEFAULT_BIN__", safeBin)
  }

  fun buildWindowsBatLauncher(): String {
    return """@echo off
setlocal
title HexBin v38.0 - WinOLS Windows Desktop
cd /d "%~dp0"
if not exist "%~dp0HexBin_WinOLS_Desktop.ps1" (
  echo [ERROR] HexBin_WinOLS_Desktop.ps1 was not found next to this launcher.
  echo Extract all files from the ZIP before running Launch_HexBin_Windows.bat.
  pause
  exit /b 1
)
echo Launching HexBin Windows Desktop Edition (All Tabs + Scrollbars + VCX Nano / OBDX)...
powershell.exe -NoProfile -STA -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0HexBin_WinOLS_Desktop.ps1"
if %ERRORLEVEL% NEQ 0 (
  set "HEXBIN_EXIT=%ERRORLEVEL%"
  echo.
  echo PowerShell reported exit code %ERRORLEVEL%. Retrying visibly once so errors remain readable...
  echo Crash log location (if created): %LOCALAPPDATA%\HexBin\ps_crash.log
  powershell.exe -NoProfile -STA -ExecutionPolicy Bypass -File "%~dp0HexBin_WinOLS_Desktop.ps1"
  pause
  exit /b %ERRORLEVEL%
)
exit /b 0
""".replace("\n", "\r\n")
  }

  fun buildDesktopShortcutCreatorBat(): String {
    return """@echo off
setlocal
cd /d "%~dp0"
set "HEXBIN_DIR=%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "${'$'}ErrorActionPreference='Stop'; ${'$'}ws = New-Object -ComObject WScript.Shell; ${'$'}dir = ${'$'}env:HEXBIN_DIR.TrimEnd('\'); ${'$'}s = ${'$'}ws.CreateShortcut([Environment]::GetFolderPath('Desktop') + '\HexBin v21.0 WinOLS.lnk'); ${'$'}s.TargetPath = Join-Path ${'$'}dir 'Launch_HexBin_Windows.bat'; ${'$'}s.WorkingDirectory = ${'$'}dir; ${'$'}s.Description = 'HexBin v21.0 WinOLS ECU Calibration, Read/Write ECM and OBDX Diagnostics Workbench'; ${'$'}s.Save()"
echo Created Desktop shortcut: HexBin v21.0 WinOLS
pause
exit /b 0
""".replace("\n", "\r\n")
  }

  fun buildWsaInstallBat(): String {
    return """@echo off
title Install Full HexBin Android APK onto Windows 11 WSA
echo Connecting to Windows Subsystem for Android (127.0.0.1:58526)...
adb connect 127.0.0.1:58526
if exist "%~dp0HexBin.apk" (
  adb install -r "%~dp0HexBin.apk"
) else (
  echo Place your exported HexBin.apk next to this script, or use Launch_HexBin_Windows.bat for the native Windows desktop GUI.
)
pause
""".replace("\n", "\r\n")
  }

  fun buildWindowsReadme(activeFileName: String, stats: BinaryStats?): String {
    return """HexBin v21.0 — Windows Desktop Full Scrollable Multi-Window, Read/Write ECM & OBDX Edition
==================================================================================================

A. Full Compose Multiplatform Desktop Installer (.MSI / .EXE):
   From the exported project root on Windows 10/11 (JDK 17+):
   - Launch Desktop App:   gradle :desktop:run
   - Build Native .MSI:    gradle :desktop:packageMsi
   - Build Native .EXE:    gradle :desktop:packageExe
   Includes visible scrollbars on EVERY tab, side panel, and separate full-screen
   OS window, Byte Range Translator, Pop-out 3D Surface Window, Batch Macro Utility,
   Read / Write ECM (UDS Programming Session, Security Seed-Key Unlock, Transfer Data),
   and 100% real SAE J2534 + USB COM + Windows Bluetooth OBDX Pro VT & VCX Nano Diagnostics.

B. Instant Zero-Dependency WinForms Workbench (Included in this ZIP):
1. Launch_HexBin_Windows.bat
   -> Double-click to launch the Windows 10/11 v21.0 GUI immediately.
      Click any tab (Overview, Hex & ASCII, 2D Cal Table, 2D Curve Plot,
      Dependency Graph, Strings, Checksums & CSV, OBDX Diagnostics)
      to open a dedicated scrollable full-screen window (press Esc to close).
2. Create_Desktop_Shortcut.bat
   -> Adds "HexBin v21.0 WinOLS" icon directly to your Windows Desktop.
3. HexBin_WinOLS_Desktop.ps1
   -> Native Windows PowerShell + .NET WinForms workbench featuring:
      * Dedicated OBDX Pro VT & VCX Nano Diagnostics Workspace (Auto-Connect, Scan Mode 01/03/07/0A DTCs,
        and Clear All DTCs Mode 04 + UDS 0x14FFFFFF with Confirmation Safety Dialog)
      * Separate Full-Screen Scrollable Window launched for every tab when clicked
      * Scrollable Byte Range Translator sidebar (ASCII, UTF-8, UTF-16LE, Int16/32/64, Float32/64)
      * Interactive 8x8 2D Calibration Table with physical unit scaling
      * Scrollable & Zoomable 2D Hex-Curve Plot (8-bit, 16-bit LoHi, 16-bit HiLo)
      * MD5, SHA-256 & CRC32 Verification + CRC32 Repair + CSV Export
4. $activeFileName & MapPack CSV
   -> Your currently loaded binary and WinOLS MapPack are bundled and auto-loaded on launch.
5. Install_WSA_Android_App.bat
   -> Optional script if you also export the full Jetpack Compose APK (Settings -> Generate APK)
      and sideload it onto Windows 11 Subsystem for Android (WSA).

Active File Checksums at Export Time:
* MD5:     ${stats?.md5Hex ?: "N/A"}
* SHA-256: ${stats?.sha256Hex ?: "N/A"}
* CRC32:   ${stats?.crc32Hex ?: "N/A"}
""".replace("\n", "\r\n")
  }

  /**
   * Builds a complete self-contained Windows .ZIP archive (`HexBin_v21_Windows_Program.zip`)
   * with the native Windows launcher, full-tab scrollable WinForms desktop GUI, desktop shortcut script,
   * active `.bin` dump, and exported MapPack CSV.
   */
  fun buildWindowsProgramZip(
    activeFileName: String,
    activeBinaryData: ByteArray,
    maps: List<WinOlsMapEntry>,
    stats: BinaryStats?,
  ): WindowsDownloadArtifact {
    val cleanBinName = activeFileName.ifBlank { "calibration.bin" }
      .replace(Regex("[\\\\/:*?\"<>|]"), "_")
    val baseName = cleanBinName.substringBeforeLast(".").ifBlank { "hexbin" }
    val zipFileName = "HexBin_v21_Windows_Program.zip"

    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      fun writeTextEntry(entryName: String, content: String) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
      }

      fun writeBytesEntry(entryName: String, data: ByteArray) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(data)
        zos.closeEntry()
      }

      writeTextEntry("Launch_HexBin_Windows.bat", buildWindowsBatLauncher())
      writeTextEntry("Create_Desktop_Shortcut.bat", buildDesktopShortcutCreatorBat())
      writeTextEntry("HexBin_WinOLS_Desktop.ps1", buildPowerShellDesktopAppScript(cleanBinName))
      writeTextEntry("Install_WSA_Android_App.bat", buildWsaInstallBat())
      writeTextEntry("README_WINDOWS.txt", buildWindowsReadme(cleanBinName, stats))

      if (activeBinaryData.isNotEmpty()) {
        writeBytesEntry(cleanBinName, activeBinaryData)
      }
      if (maps.isNotEmpty()) {
        writeTextEntry("${baseName}_mappack.csv", WinOlsEngine.exportMapPackCsv(maps))
      }
    }

    val bytes = baos.toByteArray()
    return WindowsDownloadArtifact(
      fileName = zipFileName,
      mimeType = "application/zip",
      bytes = bytes,
      summary = "Packaged $zipFileName (${String.format(Locale.US, "%.1f", bytes.size / 1024.0)} KB) with v21.0 all-tabs scrollable Windows GUI, Read/Write ECM, OBDX diagnostics, launcher, $cleanBinName & MapPack CSV"
    )
  }

  /**
   * Generates a single standalone self-extracting Windows `.bat` installer/launcher
   * that reads the chunked Base64 payload embedded inside itself (avoiding cmd.exe's 8,191-char limit),
   * writes `HexBin_WinOLS_Desktop.ps1` to `%LOCALAPPDATA%\HexBin_v21`, verifies non-zero size, and launches it.
   */
  fun buildSingleFileWindowsInstallerBat(activeFileName: String): WindowsDownloadArtifact {
    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    val psBase64 = kotlin.io.encoding.Base64.Default.encode(
      buildPowerShellDesktopAppScript(activeFileName).toByteArray(StandardCharsets.UTF_8)
    )
    val chunkedBase64 = psBase64.chunked(120).joinToString("\r\n")
    val header = $$"""@echo off
setlocal
title HexBin v21.0 Windows Installer and Launcher
set "INSTALL_DIR=%LOCALAPPDATA%\HexBin_v21"
set "HEXBIN_BAT=%~f0"
if not exist "%INSTALL_DIR%" mkdir "%INSTALL_DIR%"
echo Installing HexBin v21.0 Windows Desktop into "%INSTALL_DIR%"...
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; try { $lines=[System.IO.File]::ReadAllLines($env:HEXBIN_BAT); $idx=-1; for ($i=0; $i -lt $lines.Length; $i++) { if ($lines[$i].Trim() -eq ':: ===HEXBIN_PAYLOAD_BEGIN===') { $idx=$i; break } }; if ($idx -lt 0 -or $idx -ge ($lines.Length - 1)) { throw 'Embedded HexBin payload marker not found.' }; $b64=($lines[($idx+1)..($lines.Length-1)] -join '') -replace '\s+',''; $raw=[System.Convert]::FromBase64String($b64); if ($raw.Length -le 0) { throw 'Decoded HexBin script is empty.' }; $outPs=Join-Path $env:INSTALL_DIR 'HexBin_WinOLS_Desktop.ps1'; [System.IO.File]::WriteAllBytes($outPs,$raw); $ws=New-Object -ComObject WScript.Shell; $s=$ws.CreateShortcut([Environment]::GetFolderPath('Desktop') + '\HexBin v21.0 WinOLS.lnk'); $s.TargetPath='powershell.exe'; $s.Arguments='-NoProfile -STA -ExecutionPolicy Bypass -WindowStyle Hidden -File ' + [char]34 + $outPs + [char]34; $s.Description='HexBin v21.0 WinOLS ECU Calibration Workbench'; $s.Save() } catch { [Console]::Error.WriteLine($_.Exception.Message); exit 1 }"
if %ERRORLEVEL% NEQ 0 (
  echo Installation failed with exit code %ERRORLEVEL%.
  pause
  exit /b %ERRORLEVEL%
)
echo Installation complete! Starting HexBin v21.0 Windows Edition...
start "" powershell.exe -NoProfile -STA -ExecutionPolicy Bypass -WindowStyle Hidden -File "%INSTALL_DIR%\HexBin_WinOLS_Desktop.ps1"
exit /b 0
:: ===HEXBIN_PAYLOAD_BEGIN===
""".replace("\n", "\r\n")

    val script = header + chunkedBase64 + "\r\n"
    val bytes = script.toByteArray(StandardCharsets.UTF_8)
    return WindowsDownloadArtifact(
      fileName = "HexBin_v21_Windows_Installer.bat",
      mimeType = "application/octet-stream",
      bytes = bytes,
      summary = "Generated standalone v21.0 Windows installer (${String.format(Locale.US, "%.1f", bytes.size / 1024.0)} KB)"
    )
  }

  fun buildStandalonePowerShellArtifact(activeFileName: String): WindowsDownloadArtifact {
    val bytes = buildPowerShellDesktopAppScript(activeFileName).toByteArray(StandardCharsets.UTF_8)
    return WindowsDownloadArtifact(
      fileName = "HexBin_WinOLS_Desktop.ps1",
      mimeType = "text/plain",
      bytes = bytes,
      summary = "Generated v21.0 standalone PowerShell WinForms app (${String.format(Locale.US, "%.1f", bytes.size / 1024.0)} KB)"
    )
  }
}
