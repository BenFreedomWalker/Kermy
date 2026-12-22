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
WEBKIT_VERSION := 1.9.0
ANNOTATION_VERSION := 1.7.0
CORE_VERSION := 1.1.0
UNIFIEDPUSH_VERSION := 3.3.6
KOTLIN_VERSION := 2.2.10
TINK_VERSION := 1.24.0
PROTOBUF_VERSION := 4.33.6
R8_VERSION := 8.10.21
PROXY ?=
CURL_PROXY = $(if $(strip $(PROXY)),--proxy "$(PROXY)",)
DEPS := deps
WEBKIT_AAR := $(DEPS)/webkit-$(WEBKIT_VERSION).aar
ANNOTATION_JAR := $(DEPS)/annotation.jar
WEBKIT_JAR := $(DEPS)/webkit.jar
CORE_AAR := $(DEPS)/core-$(CORE_VERSION).aar
CORE_JAR := $(DEPS)/core.jar
UNIFIEDPUSH_AAR := $(DEPS)/connector-$(UNIFIEDPUSH_VERSION).aar
UNIFIEDPUSH_JAR := $(DEPS)/unifiedpush-connector.jar
KOTLIN_JAR := $(DEPS)/kotlin-stdlib-$(KOTLIN_VERSION).jar
KOTLIN_ANNOTATIONS_JAR := $(DEPS)/kotlin-annotations.jar
TINK_JAR := $(DEPS)/tink-android-$(TINK_VERSION).jar
PROTOBUF_JAR := $(DEPS)/protobuf-java-$(PROTOBUF_VERSION).jar
R8_JAR := $(DEPS)/r8-$(R8_VERSION).jar
JAVA_CP := $(WEBKIT_JAR):$(ANNOTATION_JAR):$(CORE_JAR):$(UNIFIEDPUSH_JAR):$(KOTLIN_JAR):$(KOTLIN_ANNOTATIONS_JAR):$(TINK_JAR):$(PROTOBUF_JAR)
DEX_JARS := $(WEBKIT_JAR) $(ANNOTATION_JAR) $(CORE_JAR) $(UNIFIEDPUSH_JAR) $(KOTLIN_JAR) $(TINK_JAR) $(PROTOBUF_JAR)

.PHONY: all clean install
.ONESHELL:
.SHELLFLAGS := -eu -c

all:
	@trap 'status=$$?; if [ "$$status" -eq 0 ]; then printf "\\n\\033[32m[BUILD SUCCESS]\\033[0m APK: %s/%s\\n" "$(OUT)" "$(APK_NAME)"; else printf "\\n\\033[31m[BUILD FAILED]\\033[0m Exit code: %s\\n" "$$status" >&2; fi' EXIT
	mkdir -p $(OUT)/classes
	mkdir -p $(DEPS)
	if [ ! -f "$(WEBKIT_JAR)" ]; then
		echo
		echo "=== AndroidX WebKit $(WEBKIT_VERSION) ==="
		echo "Download URL: https://dl.google.com/dl/android/maven2/androidx/webkit/webkit/$(WEBKIT_VERSION)/webkit-$(WEBKIT_VERSION).aar"
		echo "Save AAR as:  $(WEBKIT_AAR)"
		echo "The build extracts classes.jar from that AAR to: $(WEBKIT_JAR)"
		if [ ! -f "$(WEBKIT_AAR)" ]; then
			curl $(CURL_PROXY) -fL "https://dl.google.com/dl/android/maven2/androidx/webkit/webkit/$(WEBKIT_VERSION)/webkit-$(WEBKIT_VERSION).aar" -o "$(WEBKIT_AAR)" || { echo "Download failed. Place the AAR at $(WEBKIT_AAR) and run make again."; exit 1; }
		fi
		unzip -p "$(WEBKIT_AAR)" classes.jar > "$(WEBKIT_JAR)"
	fi
	if [ ! -f "$(ANNOTATION_JAR)" ]; then
		echo
		echo "=== AndroidX Annotation $(ANNOTATION_VERSION) ==="
		echo "Download URL: https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/$(ANNOTATION_VERSION)/annotation-$(ANNOTATION_VERSION).jar"
		echo "Save JAR as:  $(ANNOTATION_JAR)"
		curl $(CURL_PROXY) -fL "https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/$(ANNOTATION_VERSION)/annotation-$(ANNOTATION_VERSION).jar" -o "$(ANNOTATION_JAR)" || { echo "Download failed. Place the JAR at $(ANNOTATION_JAR) and run make again."; exit 1; }
	fi
	if [ ! -f "$(CORE_JAR)" ]; then
		echo
		echo "=== AndroidX Core $(CORE_VERSION) ==="
		echo "Download URL: https://dl.google.com/dl/android/maven2/androidx/core/core/$(CORE_VERSION)/core-$(CORE_VERSION).aar"
		echo "Save AAR as:  $(CORE_AAR)"
		echo "The build extracts classes.jar from that AAR to: $(CORE_JAR)"
		if [ ! -f "$(CORE_AAR)" ]; then
			curl $(CURL_PROXY) -fL "https://dl.google.com/dl/android/maven2/androidx/core/core/$(CORE_VERSION)/core-$(CORE_VERSION).aar" -o "$(CORE_AAR)" || { echo "Download failed. Place the AAR at $(CORE_AAR) and run make again."; exit 1; }
		fi
		unzip -p "$(CORE_AAR)" classes.jar > "$(CORE_JAR)"
	fi
	if [ ! -f "$(UNIFIEDPUSH_JAR)" ]; then
		echo
		echo "=== UnifiedPush Android Connector $(UNIFIEDPUSH_VERSION) ==="
		echo "Download URL: https://repo.maven.apache.org/maven2/org/unifiedpush/android/connector/$(UNIFIEDPUSH_VERSION)/connector-$(UNIFIEDPUSH_VERSION).aar"
		echo "Save AAR as:  $(UNIFIEDPUSH_AAR)"
		echo "Extract classes.jar to: $(UNIFIEDPUSH_JAR)"
		if [ ! -f "$(UNIFIEDPUSH_AAR)" ]; then
			curl $(CURL_PROXY) -fL "https://repo.maven.apache.org/maven2/org/unifiedpush/android/connector/$(UNIFIEDPUSH_VERSION)/connector-$(UNIFIEDPUSH_VERSION).aar" -o "$(UNIFIEDPUSH_AAR)" || { echo "Download failed. Place the AAR at $(UNIFIEDPUSH_AAR) and run make again."; exit 1; }
		fi
		unzip -p "$(UNIFIEDPUSH_AAR)" classes.jar > "$(UNIFIEDPUSH_JAR)"
	fi
	if [ -f "$(KOTLIN_JAR)" ] && ! unzip -tq "$(KOTLIN_JAR)" >/dev/null 2>&1; then
		echo "Invalid or incomplete archive: $(KOTLIN_JAR)"
		rm -f "$(KOTLIN_JAR)"
	fi
	if [ ! -f "$(KOTLIN_JAR)" ]; then
		echo
		echo "=== Kotlin Standard Library $(KOTLIN_VERSION) ==="
		echo "Download URL: https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/$(KOTLIN_VERSION)/kotlin-stdlib-$(KOTLIN_VERSION).jar"
		echo "Save JAR as:  $(KOTLIN_JAR)"
		curl $(CURL_PROXY) -fL "https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/$(KOTLIN_VERSION)/kotlin-stdlib-$(KOTLIN_VERSION).jar" -o "$(KOTLIN_JAR)" || { echo "Download failed. Place the JAR at $(KOTLIN_JAR) and run make again."; exit 1; }
		unzip -tq "$(KOTLIN_JAR)" >/dev/null || { rm -f "$(KOTLIN_JAR)"; echo "Downloaded file is not a valid JAR. Check the proxy/download response and run make again."; exit 1; }
	fi
	if [ ! -f "$(KOTLIN_ANNOTATIONS_JAR)" ]; then
		echo
		echo "=== JetBrains Annotations 13.0 ==="
		echo "Download URL: https://repo.maven.apache.org/maven2/org/jetbrains/annotations/13.0/annotations-13.0.jar"
		echo "Save JAR as:  $(KOTLIN_ANNOTATIONS_JAR)"
		curl $(CURL_PROXY) -fL "https://repo.maven.apache.org/maven2/org/jetbrains/annotations/13.0/annotations-13.0.jar" -o "$(KOTLIN_ANNOTATIONS_JAR)" || { echo "Download failed. Place the JAR at $(KOTLIN_ANNOTATIONS_JAR) and run make again."; exit 1; }
	fi
	if [ -f "$(TINK_JAR)" ] && ! unzip -tq "$(TINK_JAR)" >/dev/null 2>&1; then
		echo "Invalid or incomplete archive: $(TINK_JAR)"
		rm -f "$(TINK_JAR)"
	fi
	if [ ! -f "$(TINK_JAR)" ]; then
		echo
		echo "=== Google Tink Android $(TINK_VERSION) ==="
		echo "Download URL: https://repo.maven.apache.org/maven2/com/google/crypto/tink/tink-android/$(TINK_VERSION)/tink-android-$(TINK_VERSION).jar"
		echo "Save JAR as:  $(TINK_JAR)"
		curl $(CURL_PROXY) -fL "https://repo.maven.apache.org/maven2/com/google/crypto/tink/tink-android/$(TINK_VERSION)/tink-android-$(TINK_VERSION).jar" -o "$(TINK_JAR)" || { echo "Download failed. Place the JAR at $(TINK_JAR) and run make again."; exit 1; }
		unzip -tq "$(TINK_JAR)" >/dev/null || { rm -f "$(TINK_JAR)"; echo "Downloaded file is not a valid JAR. Check the proxy/download response and run make again."; exit 1; }
	fi
	if [ ! -f "$(PROTOBUF_JAR)" ]; then
		echo
		echo "=== Protocol Buffers $(PROTOBUF_VERSION) ==="
		echo "Download URL: https://repo.maven.apache.org/maven2/com/google/protobuf/protobuf-java/$(PROTOBUF_VERSION)/protobuf-java-$(PROTOBUF_VERSION).jar"
		echo "Save JAR as:  $(PROTOBUF_JAR)"
		curl $(CURL_PROXY) -fL "https://repo.maven.apache.org/maven2/com/google/protobuf/protobuf-java/$(PROTOBUF_VERSION)/protobuf-java-$(PROTOBUF_VERSION).jar" -o "$(PROTOBUF_JAR)" || { echo "Download failed. Place the JAR at $(PROTOBUF_JAR) and run make again."; exit 1; }
	fi
	if [ ! -f "$(R8_JAR)" ]; then
		echo
		echo "=== Android D8 $(R8_VERSION) ==="
		echo "Download URL: https://storage.googleapis.com/r8-releases/raw/$(R8_VERSION)/r8.jar"
		curl $(CURL_PROXY) -fL "https://storage.googleapis.com/r8-releases/raw/$(R8_VERSION)/r8.jar" -o "$(R8_JAR)" || { echo "Download failed. Place the R8 JAR at $(R8_JAR) and run make again."; exit 1; }
	fi
	javac -source 8 -target 8 -encoding UTF-8 -bootclasspath $(ANDROID_JAR) -classpath "$(JAVA_CP)" -d $(OUT)/classes $(SRC)
	jar cf $(OUT)/classes.jar -C $(OUT)/classes .
	java -cp "$(R8_JAR)" com.android.tools.r8.D8 --min-api 24 --lib $(ANDROID_JAR) --classpath $(WEBKIT_JAR) --classpath $(ANNOTATION_JAR) --classpath $(CORE_JAR) --classpath $(UNIFIEDPUSH_JAR) --classpath $(KOTLIN_JAR) --classpath $(KOTLIN_ANNOTATIONS_JAR) --classpath $(TINK_JAR) --classpath $(PROTOBUF_JAR) --output $(OUT) $(OUT)/classes.jar $(DEX_JARS)
	mkdir -p $(HOME)/.android
	if [ ! -f "$(DEBUG_KEYSTORE)" ]; then
		keytool -genkeypair -v -keystore "$(DEBUG_KEYSTORE)" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
	fi
	mkdir -p $(OUT)
	$(TOOLS)/aapt2 compile --dir app/src/main/res -o $(OUT)/resources.zip
	$(TOOLS)/aapt2 link -o $(OUT)/base.apk -I $(ANDROID_JAR) --manifest app/src/main/AndroidManifest.xml --min-sdk-version 24 --target-sdk-version 35 -R $(OUT)/resources.zip
	(cd $(OUT) && zip -q -u base.apk classes*.dex)
	$(TOOLS)/zipalign -f 4 $(OUT)/base.apk $(APK)
	$(TOOLS)/apksigner sign --ks $(DEBUG_KEYSTORE) --ks-pass pass:android --key-pass pass:android $(APK)
	$(TOOLS)/apksigner verify $(APK)

install: all
	adb install -r $(APK)

clean:
	rm -rf $(OUT)
