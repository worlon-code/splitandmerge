# Changes the password of the release key, and puts the key and the password into the GitHub secrets.
# Run it yourself, in your own terminal. What you type is not shown, and nothing is printed but the certificate.
$ErrorActionPreference = "Stop"
$root = (Resolve-Path "$PSScriptRoot\..\..").Path
$key = "$root\secrets\keystore.jks"
$properties = "$root\secrets\keystore.properties"
$releaseCertificate = "ED:16:B8:CC:A6:D1:2F:E3:76:F8:E7:E4:78:F1:C8:BC:C1:7C:75:44:3B:5A:98:F8:FC:42:27:AA:98:5B:1A:26"
$keytool = "$env:JAVA_HOME\bin\keytool.exe"

function Read-Password($question) {
    $secure = Read-Host $question -AsSecureString
    [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}

function Test-ReleaseKey($variable) {
    $listing = & $keytool -list -keystore $key -alias releasekey "-storepass:env" $variable
    if ($LASTEXITCODE -ne 0) { return $false }
    return [bool]($listing | Select-String -SimpleMatch $releaseCertificate)
}

if (-not (Test-Path $key)) { throw "No key at $key" }
try {
    $env:KEY_OLD = Read-Password "Present password"
    if (-not (Test-ReleaseKey "KEY_OLD")) { throw "That password does not open the release key. Nothing was changed." }

    $env:KEY_NEW = Read-Password "New password (6 or more letters, digits or signs)"
    if ($env:KEY_NEW -cne (Read-Password "New password again")) { throw "The two differ. Nothing was changed." }
    if ($env:KEY_NEW -cnotmatch '^[!-~]{6,}$') { throw "Use 6 or more characters, without spaces and accents. Nothing was changed." }

    Copy-Item $key "$root\secrets\keystore.before-password-change.jks" -Force
    & $keytool -storepasswd -keystore $key "-storepass:env" KEY_OLD "-new:env" KEY_NEW
    if ($LASTEXITCODE -ne 0) { throw "The password could not be changed. A copy of the key is beside it." }
    if (-not (Test-ReleaseKey "KEY_NEW")) { throw "The key does not open with the new password. Copy keystore.before-password-change.jks back." }

    $escaped = $env:KEY_NEW.Replace('\', '\\')
    $text = "storeFile=secrets/keystore.jks`nkeyAlias=releasekey`nstorePassword=$escaped`n"
    [IO.File]::WriteAllText($properties, $text, (New-Object Text.UTF8Encoding $false))
    Write-Host "Password changed. It is in secrets\keystore.properties." -ForegroundColor Green

    [Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | gh secret set KEYSTORE_B64 --repo worlon-code/splitandmerge
    if ($LASTEXITCODE -ne 0) { throw "KEYSTORE_B64 was not saved on GitHub." }
    [Convert]::ToBase64String([IO.File]::ReadAllBytes($properties)) | gh secret set KEYPROPS_B64 --repo worlon-code/splitandmerge
    if ($LASTEXITCODE -ne 0) { throw "KEYPROPS_B64 was not saved on GitHub." }
    Write-Host "GitHub secrets updated. Keep a copy of the secrets folder somewhere else too." -ForegroundColor Green
}
finally {
    Remove-Item Env:KEY_OLD, Env:KEY_NEW -ErrorAction SilentlyContinue
}
