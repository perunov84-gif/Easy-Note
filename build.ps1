$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$bt="$env:ANDROID_HOME/build-tools/36.0.0"
$jar="$env:ANDROID_HOME/platforms/android-35/android.jar"
function Invoke-BuildStep { $exe=$args[0];$params=$args[1..($args.Count-1)]; & $exe @params; if($LASTEXITCODE){throw $exe} }
$key="$HOME/.android/easy-note-release"
$backup=$env:EASY_NOTE_BACKUP_DIR
if (!$backup) { throw "Set EASY_NOTE_BACKUP_DIR to a secure directory outside the repository." }
if(!(Test-Path "$key/release.p12")){
 if(Test-Path "$backup/release.p12"){throw 'Restore key first'}
 New-Item -ItemType Directory -Force $key,$backup | Out-Null
 $env:EASY_PASS=[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
 ConvertTo-SecureString $env:EASY_PASS -AsPlainText -Force | ConvertFrom-SecureString | Set-Content "$key/pass.dpapi"
 Invoke-BuildStep keytool -genkeypair -alias easy -keystore "$key/release.p12" '-storepass:env' EASY_PASS -keyalg RSA -keysize 3072 -validity 15000 -dname 'CN=AP Easy Note'
 Copy-Item "$key/*" $backup
}
if((Get-FileHash "$key/release.p12").Hash -ne (Get-FileHash "$backup/release.p12").Hash){throw 'Backup mismatch'}
$env:EASY_PASS=[Net.NetworkCredential]::new('',(Get-Content "$key/pass.dpapi" | ConvertTo-SecureString)).Password
$dir='build/'+[guid]::NewGuid().ToString()
New-Item -ItemType Directory "$dir/classes","$dir/dex" | Out-Null
Invoke-BuildStep "$bt/aapt2.exe" compile --dir res -o "$dir/res.zip"
Invoke-BuildStep "$bt/aapt2.exe" link -I $jar --manifest AndroidManifest.xml -A assets --java $dir -o "$dir/raw.apk" "$dir/res.zip"
Invoke-BuildStep javac -encoding UTF-8 -source 8 -target 8 -classpath $jar -d "$dir/classes" Main.java "$dir/com/ap/easynote/R.java"
Invoke-BuildStep jar cf "$dir/code.jar" -C "$dir/classes" .
Invoke-BuildStep "$bt/d8.bat" --lib $jar --min-api 26 --output "$dir/dex" "$dir/code.jar"
Copy-Item "$dir/dex/classes.dex" "$dir/classes.dex"
Push-Location $dir
try{Invoke-BuildStep "$bt/aapt.exe" add raw.apk classes.dex}finally{Pop-Location}
Invoke-BuildStep "$bt/zipalign.exe" -p 4 "$dir/raw.apk" "$dir/aligned.apk"
$out="build/Easy-Note-1.0.0.apk"
Invoke-BuildStep "$bt/apksigner.bat" sign --ks "$key/release.p12" --ks-pass env:EASY_PASS --out $out "$dir/aligned.apk"
Invoke-BuildStep "$bt/apksigner.bat" verify --print-certs $out
& "$bt/aapt.exe" dump badging $out | Select-Object -First 4

