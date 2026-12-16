# Entry point for recurring operations. adb verbs target the only connected device;
# set ANDROID_SERIAL to pick one when the phone and the emulator are both attached.
GRADLE := ./gradlew --console=plain

.PHONY: setup test lint limits perms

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
