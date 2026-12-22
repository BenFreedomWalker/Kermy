# Kermy

Kermy is a lightweight Android browser and WebApp manager that turns websites into WebApps.

Use it as a normal browser, create WebApps for the websites you want, and keep them organized in one place. Each WebApp can have its own name, icon, and settings.

## Features

- **Isolation:** Keep WebApps isolated from one another using Kermy's sandbox settings.
- **Tabs:** Open and manage multiple pages while browsing.
- **Ad and tracker blocking:** Coming soon, I'm still working on it.
- **Dark mode:** Use a dark interface and apply dark styling to websites.
- **Import and export:** Back up and transfer your WebApp list using JSON files.
- **Default browser:** Set Kermy as your Android device's default browser.

# Limitation

The main limitation is background Web Push notifications.

Kermy is built on Android WebView, which does not provide the full Web Push infrastructure available in browsers such as Google Chrome.

As a result, websites that depend on Service Workers and the Push API cannot reliably deliver push notifications in the background.

## Build

### Requirements

- Android SDK
- Android SDK Platform
- Android SDK Build Tools
- Java JDK

### Building

Clone the repository:

```bash
git clone https://github.com/BenFreedomWalker/Kermy.git
cd Kermy
```

Set your Android SDK location:

```bash
export ANDROID_HOME="$HOME/android-sdk"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/35.0.0:$PATH"
```

Build the APK using the project's makefile:

```bash
make
```

The generated APK will be available in the project's build output directory.


## Support development

If ScreenShutter is useful to you and you'd like to support its development, you can send a tip through Keeper using the GRAM address below:

```text
UQBYSIOzAMkxo1ZWbsFbg7-1vZd2cZbXsEQqYJ
```

Thank you for supporting independent software development.

## License

ScreenShutter is free and open-source software licensed under the [GNU General Public License v3.0](LICENSE).
