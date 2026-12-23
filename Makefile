# Entry point for recurring operations. adb verbs target the only connected device;
# set ANDROID_SERIAL to pick one when the phone and the emulator are both attached.
GRADLE := ./gradlew --console=plain
ADB ?= adb
PACKAGE := com.github.terminallauncher

.PHONY: release setup test lint limits perms crashes install uninstall home home-status apk-size notif-allow notif-deny notif-status widgets-status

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

LISTENER := $(PACKAGE)/$(PACKAGE).platform.NotificationRowsListener

# Notification access on the connected device (the user does it in Settings on a real phone)
notif-allow:
	$(ADB) shell cmd notification allow_listener $(LISTENER)

notif-deny:
	$(ADB) shell cmd notification disallow_listener $(LISTENER)

# Prints `listener collegato` when the system has bound the service, `accesso non concesso` when the access is off
notif-status:
	@if $(ADB) shell dumpsys notification | sed -n '/Live notification listeners/,/Snoozed/p' | grep -q '$(PACKAGE)'; then \
	echo 'listener collegato'; \
	elif $(ADB) shell settings get secure enabled_notification_listeners | grep -q '$(PACKAGE)'; then \
	echo 'accesso concesso, listener non collegato'; \
	else echo 'accesso non concesso'; fi

# Signed, R8-shrunk release: verifies the signature and copies the APK to dist/ named after versionName
BUILD_TOOLS := $(lastword $(sort $(wildcard $(HOME)/Android/Sdk/build-tools/*)))
APKSIGNER ?= $(BUILD_TOOLS)/apksigner
RELEASE_APK := app/build/outputs/apk/release/app-release.apk
VERSION_NAME = $(shell sed -n 's/^ *versionName = "\(.*\)"/\1/p' app/build.gradle.kts)

release:
	$(GRADLE) assembleRelease
	$(APKSIGNER) verify --print-certs $(RELEASE_APK)
	mkdir -p dist
	cp $(RELEASE_APK) dist/terminal-launcher-$(VERSION_NAME).apk

# SIGNAL (assets/plan.md): widgets saved on the device, "N widget, P pagine, formato 1|2", no provider names
widgets-status:
	@scripts/widgets_status.sh
