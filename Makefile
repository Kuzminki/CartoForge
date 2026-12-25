GRADLE ?= gradle
GRADLE_ARGS ?= --no-daemon

APP_NAME := CartoForge
BUILD_DIR := app/build
APP_BUNDLE := $(BUILD_DIR)/compose/binaries/main/app/$(APP_NAME).app
DIST_DIR ?= dist/macos
INSTALL_DIR ?= $(HOME)/Applications
INSTALLED_APP := $(INSTALL_DIR)/$(APP_NAME).app

.PHONY: help prepare build app run open-app package install install-app uninstall-app clean

help:
	@printf '%s\n' \
	  'make build          Compile the application (does not run tests)' \
	  'make app            Build the macOS .app bundle' \
	  'make run            Run the application from Gradle' \
	  'make open-app       Build and open the .app bundle' \
	  'make package        Build a macOS DMG in dist/macos/' \
	  'make install-app    Copy the .app to ~/Applications and launch it' \
	  'make uninstall-app  Remove the app from ~/Applications' \
	  'make clean          Remove Gradle build artifacts'

prepare:
	@command -v "$(GRADLE)" >/dev/null 2>&1 || { echo "Gradle not found. Install Gradle 8.10.x or set GRADLE=/path/to/gradle."; exit 127; }
	@mkdir -p "$(DIST_DIR)"

build: prepare
	$(GRADLE) $(GRADLE_ARGS) :app:assemble

app: prepare
	$(GRADLE) $(GRADLE_ARGS) :app:createDistributable
	@test -d "$(APP_BUNDLE)" || { echo "Build output not found: $(APP_BUNDLE)"; exit 1; }

run: prepare
	$(GRADLE) $(GRADLE_ARGS) :app:run

open-app: app
	open "$(APP_BUNDLE)"

package: prepare
	$(GRADLE) $(GRADLE_ARGS) :app:stageMacDmg

install: install-app

install-app: app
	@test -n "$(HOME)" || { echo 'HOME is not set; refusing to install.'; exit 1; }
	@mkdir -p "$(INSTALL_DIR)"
	rm -rf "$(INSTALLED_APP)"
	ditto "$(APP_BUNDLE)" "$(INSTALLED_APP)"
	open "$(INSTALLED_APP)"

uninstall-app:
	@test -n "$(HOME)" || { echo 'HOME is not set; refusing to uninstall.'; exit 1; }
	rm -rf "$(INSTALLED_APP)"

clean:
	$(GRADLE) $(GRADLE_ARGS) :app:clean
