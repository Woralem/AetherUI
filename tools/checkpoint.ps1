param(
 [Parameter(Mandatory=$true)][ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+$')][string]$Version,
 [Parameter(Mandatory=$true)][string]$Note
)
$ErrorActionPreference='Stop'
if(!(Test-Path 'gradle.properties') -or !(Get-Content 'gradle.properties' | Where-Object {$_ -eq "mod_version=$Version"})){throw 'Run from SDK root for the matching version'}
$gradleHome=if($env:GRADLE_USER_HOME){$env:GRADLE_USER_HOME}else{Join-Path $HOME '.gradle'}
$dest="dist/$Version"
if(Test-Path "$dest/READY.txt"){throw "Checkpoint already exists"}
$stage=".local/pack-$Version-$([guid]::NewGuid().ToString('N'))"
$sdk="$stage/sdk"
$repo="$sdk/repo/dev/aetherui/aether-ui"
New-Item -ItemType Directory -Force -Path $stage,$dest,$sdk,"$sdk/example",$repo|Out-Null
$src=@('.gitignore','gradle','gradle.properties','gradlew','gradlew.bat','settings.gradle','build.gradle','LICENSE','README.md','ROADMAP.md','src','docs','media','AGENTS.md')
if(Test-Path 'site'){$src+='site'}
if(Test-Path 'tools'){$src+='tools'}
foreach($part in 'CHANGELOG.md','SECURITY.md','CONTRIBUTING.md','THIRD_PARTY_NOTICES.md','.gitattributes'){
 if(Test-Path -LiteralPath $part){$src+=$part}
}
Copy-Item -LiteralPath $src -Destination $sdk -Recurse -Force
if(Test-Path '.github/preview'){
 New-Item -ItemType Directory -Force -Path "$sdk/.github"|Out-Null
 Copy-Item -LiteralPath '.github/preview' -Destination "$sdk/.github" -Recurse -Force
 $src+='.github/preview'
}
Copy-Item -LiteralPath 'example/src','example/settings.gradle','example/build.gradle' -Destination "$sdk/example" -Recurse -Force
$counts=@()
foreach($v in 3,4){
 $base=if($v -eq 3){'build'}else{'build/mc26.4'}
 $count=0
 foreach($f in Get-ChildItem "$base/test-results/test/*.xml"){
   $s=([xml](Get-Content $f.FullName -Raw -Encoding UTF8)).testsuite
   if([int]$s.failures -or [int]$s.errors -or [int]$s.skipped){throw 'Tests failed'}
   $count+=[int]$s.tests
 }
 if($count -lt 64){throw "Missing tests $v"}
 $counts+="Minecraft 26.$v — $count"
}
@("# Aether UI $Version","",$Note,"","## Тесты","",$counts[0],$counts[1],"","См. INSTALL.md и GPU-TEST.md. Установочные архивы разделены по версии Minecraft. SDK включает код и локальный Maven. Проверки на физической видеокарте выполняются отдельно.") |Set-Content "$dest/CHECKPOINT.md" -Encoding UTF8
Copy-Item "$dest/CHECKPOINT.md" -Destination "$sdk/docs"
Copy-Item docs/GPU-TEST.md -Destination "$dest/GPU-TEST.md"
Copy-Item site/gpu.html -Destination "$dest/GPU-REPORT.html"
foreach($v in 3,4){
 $lib=if($v -eq 3){$Version}else{"$Version+mc26.4"}
 $base=if($v -eq 3){'build'}else{'build/mc26.4'}
 $app="$stage/client$v"
 New-Item -ItemType Directory -Force -Path "$app/mods","$app/licenses"|Out-Null
 $api=(Get-ChildItem "$gradleHome/caches/modules-2/files-2.1/net.fabricmc.fabric-api/fabric-api/0.169.4+26.$v" -Recurse -Filter "fabric-api-0.169.4+26.$v.jar").FullName
 if(@($api).Count -ne 1 -or !$api){throw "Expected Fabric API for 26.$v"}
 Copy-Item -LiteralPath "$base/libs/aether-ui-$lib.jar","$base/libs/aether-demo-$lib.jar",$api -Destination "$app/mods" -Force
 Copy-Item -LiteralPath "$base/libs/aether-ui-$lib.jar" -Destination $dest -Force
 Copy-Item -LiteralPath "$base/repo/dev/aetherui/aether-ui/$lib" -Destination $repo -Recurse -Force
 Copy-Item -LiteralPath 'docs/INSTALL.md','docs/GPU-TEST.md',"$dest/CHECKPOINT.md",'LICENSE','build/media/aether-media' -Destination $app -Force -Recurse
 Copy-Item -LiteralPath 'docs/Apache-2.0.txt','src/main/resources/assets/aether-ui/fonts/OFL.txt' -Destination "$app/licenses" -Force
 Copy-Item site/gpu.html -Destination "$app/GPU-REPORT.html"
 $zip="$dest/AetherUI-$Version-MC26.$v-Windows-x64.zip"
 tar.exe -acf $zip -C $app mods aether-media INSTALL.md GPU-TEST.md GPU-REPORT.html CHECKPOINT.md LICENSE licenses
 if($LASTEXITCODE){throw "Failed $zip"}
}
$zip="$dest/AetherUI-$Version-SDK.zip"
tar.exe -acf $zip -C $sdk @src example repo
if($LASTEXITCODE){throw 'SDK tar'}
$listing=tar.exe -tf $zip
if($listing -match '(^|/)(\.local|saves|run|build|\.gradle|\.git|options.txt)(/|$)|\.(exe|dll)$'){throw 'Invalid entry'}
foreach($face in 'Medium','Bold'){
 foreach($ext in 'bin','csv','kern'){
  if(!($listing -contains "src/atlas/data/$face.$ext")){throw "Missing atlas file $face.$ext"}
 }
}
$verify=".local/check-$Version"
if(Test-Path $verify){$verify="$stage/check"}
foreach($tag in 'sdk','client3','client4'){
 $out="$verify/$tag"
 New-Item -ItemType Directory -Force -Path $out|Out-Null
 $v=$tag[-1]
 $pack=if($tag -eq 'sdk'){$zip}else{"$dest/AetherUI-$Version-MC26.$v-Windows-x64.zip"}
 tar.exe -xf $pack -C $out
 if($LASTEXITCODE){throw $tag}
}
foreach($v in 3,4){
 $lib=if($v -eq 3){$Version}else{"$Version+mc26.4"}
 $app="$verify/client$v"
 if(!(Test-Path "$app/GPU-REPORT.html")){throw "GPU viewer missing"}
 if((Get-ChildItem "$app/mods" -File).Count -ne 3){throw "Mod count"}
 foreach($kind in 'ui','demo'){
  $jar="aether-$kind-$lib.jar"
  $path="$app/mods/$jar"
  $hash=(Get-FileHash -LiteralPath $path).Hash
  $base=if($v -eq 3){'build'}else{'build/mc26.4'}
  if((Get-FileHash "$base/libs/$jar").Hash -ne $hash){throw 'JAR hash'}
  $meta=tar.exe -xOf $path 'fabric.mod.json'|ConvertFrom-Json
  if($meta.depends.minecraft -ne "26.$v" -or $meta.version -ne $lib){throw 'metadata'}
  $files=tar.exe -tf $path
  if($files -match 'assets/minecraft/'){throw 'Vanilla assets'}
  if($kind -eq 'ui'){
   if($files -match 'MarketScreen|PrismGame' -or !($files -contains 'assets/aether-ui/interface.bin')){throw 'Core'}
   if((Get-FileHash "$verify/sdk/repo/dev/aetherui/aether-ui/$lib/$jar").Hash -ne $hash){throw 'repo'}
  }elseif(!($files -contains 'dev/aetherui/client/screen/MarketScreen.class')){throw 'Demo'}
 }
}
Get-ChildItem $dest -File|Where-Object {$_.Extension -in '.jar','.zip','.html','.md'}|ForEach-Object {((Get-FileHash $_.FullName).Hash.ToLowerInvariant()+'  '+$_.Name)}|Set-Content -Encoding ascii "$dest/SHA256SUMS.txt"
$counts|Set-Content -Encoding utf8 "$dest/READY.txt"
Get-ChildItem $dest -File|Select-Object Name,Length
