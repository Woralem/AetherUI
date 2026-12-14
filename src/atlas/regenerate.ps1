# Optional. Use the official msdf-atlas-gen 1.4 CLI, not included with Aether.
param([Parameter(Mandatory=$true)][string]$Generator)
$ErrorActionPreference='Stop'
$fonts=Join-Path $PSScriptRoot '../main/resources/assets/aether-ui/fonts'
$data=Join-Path $PSScriptRoot 'data'
$chars='[32,126] [160,255] [1024,1119] [8211,8226] 8230 8364 8381 8470 [8592,8595] 8722 10003'
foreach ($face in 'Medium','Bold') {
    & $Generator -font "$fonts/Inter-$face.ttf" -chars $chars -type mtsdf -format bin -size 44 -pxrange 8 -yorigin top -dimensions 768 768 -threads 3 -imageout "$data/$face.bin" -csv "$data/$face.csv"
    if ($LASTEXITCODE) {throw "Generation failed for $face"}
    & java '-Djava.awt.headless=true' "$PSScriptRoot/Kerning.java" "$fonts/Inter-$face.ttf" "$data/$face.csv" "$data/$face.kern"
    if ($LASTEXITCODE) {throw "Kerning failed for $face"}
}
