# Entry point for recurring operations. adb verbs target the only connected device;
# set ANDROID_SERIAL to pick one when the phone and the emulator are both attached.
GRADLE := ./gradlew --console=plain
ADB ?= adb
PACKAGE := com.github.terminallauncher

.PHONY: setup test lint limits perms crashes install uninstall home home-status apk-size

setup:
	$(GRADLE) assembleDebug

test:
	$(GRADLE) testDebugUnitTest

lint: limits
	$(GRADLE) lintDebug
	scripts/check_invariants.sh

limits:
	scripts/check_limits.sh

perms: setup
	scripts/check_perms.sh

# SIGNAL (assets/plan.md): crashes of the launcher recorded by DropBoxManager, expected 0. One
# "Process:" header per crash entry, so stack-trace lines naming the package are not counted twice.
crashes:
	@$(ADB) shell dumpsys dropbox --print data_app_crash | grep -c '^Process: $(PACKAGE)$$' || true

APK := app/build/outputs/apk/debug/app-debug.apk

install: setup
	$(ADB) install -r $(APK)

# Uninstalling the Home app makes Android fall back to the manufacturer launcher, which stays enabled
uninstall:
	$(ADB) uninstall $(PACKAGE)

# Opens the system "Default home app" page to choose or restore the Home
home:
	$(ADB) shell am start -a android.settings.HOME_SETTINGS

# Prints the activity that answers the Home button now
home-status:
	@$(ADB) shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1

# Size in bytes of the debug APK, to compare before and after a change that adds assets
apk-size: setup
	@stat -c %s $(APK)
