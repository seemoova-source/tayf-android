#!/bin/bash
set -e
B=/workspace/tayf
TC=/tmp/tc
AJ=$TC/p/android-34/android.jar
BT=$TC/bt/android-14
export JAVA_HOME=$TC/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
: "${TAYF_KS_PASS:?set TAYF_KS_PASS to the keystore password (kept in the vault, not in this repo)}"
W=/tmp/build
rm -rf $W; mkdir -p $W/gen $W/classes $W/dex
echo "1/6 aapt2 compile"
$BT/aapt2 compile --dir $B/res -o $W/res.zip
echo "2/6 aapt2 link"
$BT/aapt2 link -o $W/base.apk -I $AJ --manifest $B/AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 34 --version-code 2 --version-name 1.0.1 \
  --java $W/gen -A $B/assets $W/res.zip
echo "3/6 javac"
find $B/src $W/gen -name '*.java' > $W/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJ -classpath $AJ -d $W/classes @$W/sources.txt 2>&1 | grep -v 'bootstrap class path' || true
echo "4/6 d8"
find $W/classes -name '*.class' > $W/classes.txt
$BT/d8 --lib $AJ --min-api 24 --release --output $W/dex @$W/classes.txt
echo "5/6 package"
cd $W/dex && zip -q $W/base.apk classes.dex && cd $W
$BT/zipalign -f 4 $W/base.apk $W/aligned.apk
echo "6/6 sign"
$BT/apksigner sign --ks $B/tayf-release.jks --ks-pass env:TAYF_KS_PASS --key-pass env:TAYF_KS_PASS \
  --ks-key-alias tayf --out $B/tayf.apk $W/aligned.apk
$BT/apksigner verify --print-certs $B/tayf.apk | head -5
ls -l $B/tayf.apk
