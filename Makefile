ANDROID_HOME ?= $(HOME)/android-sdk
PLATFORM ?= android-35
BUILD_TOOLS ?= 35.0.0
OUT := build
APK_NAME := Kermy-$(shell date +%H%M-%Y%m%d).apk
APK := $(OUT)/$(APK_NAME)
TOOLS := $(ANDROID_HOME)/build-tools/$(BUILD_TOOLS)
ANDROID_JAR := $(ANDROID_HOME)/platforms/$(PLATFORM)/android.jar
DEBUG_KEYSTORE := $(HOME)/.android/debug.keystore
SRC := $(shell find app/src/main/java -name '*.java')
RES := $(shell find app/src/main/res -type f)

.PHONY: all clean install
.ONESHELL:
.SHELLFLAGS := -eu -c

all:
	@trap 'status=$$?; if [ "$$status" -eq 0 ]; then printf "\\n\\033[32m[BUILD SUCCESS]\\033[0m APK: %s/%s\\n" "$(OUT)" "$(APK_NAME)"; else printf "\\n\\033[31m[BUILD FAILED]\\033[0m Exit code: %s\\n" "$$status" >&2; fi' EXIT
	mkdir -p $(OUT)/classes
	javac -source 8 -target 8 -encoding UTF-8 -bootclasspath $(ANDROID_JAR) -d $(OUT)/classes $(SRC)
	$(TOOLS)/d8 --min-api 23 --lib $(ANDROID_JAR) --output $(OUT) $$(find $(OUT)/classes -name '*.class')
	mkdir -p $(HOME)/.android
	if [ ! -f "$(DEBUG_KEYSTORE)" ]; then
		keytool -genkeypair -v -keystore "$(DEBUG_KEYSTORE)" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
	fi
	mkdir -p $(OUT)
	$(TOOLS)/aapt2 compile --dir app/src/main/res -o $(OUT)/resources.zip
	$(TOOLS)/aapt2 link -o $(OUT)/base.apk -I $(ANDROID_JAR) --manifest app/src/main/AndroidManifest.xml --min-sdk-version 23 --target-sdk-version 35 -R $(OUT)/resources.zip
	(cd $(OUT) && zip -q -u base.apk classes.dex)
	$(TOOLS)/zipalign -f 4 $(OUT)/base.apk $(APK)
	$(TOOLS)/apksigner sign --ks $(DEBUG_KEYSTORE) --ks-pass pass:android --key-pass pass:android $(APK)
	$(TOOLS)/apksigner verify $(APK)

install: all
	adb install -r $(APK)

clean:
	rm -rf $(OUT)
