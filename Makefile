# Entry point for recurring operations. adb verbs target the only connected device;
# set ANDROID_SERIAL to pick one when the phone and the emulator are both attached.
GRADLE := ./gradlew --console=plain
ADB ?= adb
PACKAGE := com.github.terminallauncher

.PHONY: setup test lint limits perms crashes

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
