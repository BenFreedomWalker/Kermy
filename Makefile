ANDROID_HOME ?= $(HOME)/android-sdk
PLATFORM ?= android-35
BUILD_TOOLS ?= 35.0.0
PACKAGE := com.benfreedomwalker.kermy
SRC := $(shell find app/src/main/java -name '*.java')
OUT := build
TOOLS := $(ANDROID_HOME)/build-tools/$(BUILD_TOOLS)
ANDROID_JAR := $(ANDROID_HOME)/platforms/$(PLATFORM)/android.jar
DEBUG_KEYSTORE := $(HOME)/.android/debug.keystore

.PHONY: all clean install
all: $(OUT)/Kermy.apk

$(OUT)/classes.dex: $(SRC)
	mkdir -p $(OUT)/classes
	javac -source 8 -target 8 -encoding UTF-8 -bootclasspath $(ANDROID_JAR) -d $(OUT)/classes $(SRC)
	$(TOOLS)/d8 --min-api 23 --lib $(ANDROID_JAR) --output $(OUT) $$(find $(OUT)/classes -name '*.class')
	touch $@

$(DEBUG_KEYSTORE):
	mkdir -p $(HOME)/.android
	keytool -genkeypair -v -keystore $@ -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

$(OUT)/Kermy.apk: app/src/main/AndroidManifest.xml $(OUT)/classes.dex $(DEBUG_KEYSTORE)
	$(TOOLS)/aapt2 link -o $(OUT)/base.apk -I $(ANDROID_JAR) --manifest app/src/main/AndroidManifest.xml --min-sdk-version 23 --target-sdk-version 35
	cd $(OUT) && zip -q -u base.apk classes.dex
	$(TOOLS)/zipalign -f 4 $(OUT)/base.apk $@
	$(TOOLS)/apksigner sign --ks $(DEBUG_KEYSTORE) --ks-pass pass:android --key-pass pass:android $@
	$(TOOLS)/apksigner verify $@

install: $(OUT)/Kermy.apk
	adb install -r $<

clean:
	rm -rf $(OUT)
