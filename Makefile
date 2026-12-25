GRADLE ?= $(shell command -v gradle 2>/dev/null || printf './gradlew')
GRADLE_ARGS ?= --no-daemon
JAVA_HOME ?= $(shell if brew --prefix openjdk@21 >/dev/null 2>&1; then printf '%s/libexec/openjdk.jdk/Contents/Home' "$$(brew --prefix openjdk@21)"; else /usr/libexec/java_home -v 21 2>/dev/null; fi)
JAVA_TOOL_OPTIONS ?= -Djavax.net.ssl.trustStore=NONE -Djavax.net.ssl.trustStoreType=KeychainStore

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
	@test -x "$(GRADLE)" || { echo "Gradle wrapper not found or not executable: $(GRADLE)"; exit 127; }
	@test -x "$(JAVA_HOME)/bin/java" || { echo "JDK 21 not found. Install OpenJDK 21 with Homebrew or set JAVA_HOME to a JDK 21 installation."; exit 127; }
	@"$(JAVA_HOME)/bin/java" -version 2>&1 | grep -Eq 'version "21\.' || { echo "JAVA_HOME must point to JDK 21: $(JAVA_HOME)"; exit 1; }
	@mkdir -p "$(DIST_DIR)"

build: prepare
	JAVA_HOME="$(JAVA_HOME)" JAVA_TOOL_OPTIONS="$(JAVA_TOOL_OPTIONS)" $(GRADLE) $(GRADLE_ARGS) :app:assemble

app: prepare
	JAVA_HOME="$(JAVA_HOME)" JAVA_TOOL_OPTIONS="$(JAVA_TOOL_OPTIONS)" $(GRADLE) $(GRADLE_ARGS) :app:createDistributable
	@test -d "$(APP_BUNDLE)" || { echo "Build output not found: $(APP_BUNDLE)"; exit 1; }

run: prepare
	JAVA_HOME="$(JAVA_HOME)" JAVA_TOOL_OPTIONS="$(JAVA_TOOL_OPTIONS)" $(GRADLE) $(GRADLE_ARGS) :app:run

open-app: app
	open "$(APP_BUNDLE)"

package: prepare
	JAVA_HOME="$(JAVA_HOME)" JAVA_TOOL_OPTIONS="$(JAVA_TOOL_OPTIONS)" $(GRADLE) $(GRADLE_ARGS) :app:stageMacDmg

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
	JAVA_HOME="$(JAVA_HOME)" JAVA_TOOL_OPTIONS="$(JAVA_TOOL_OPTIONS)" $(GRADLE) $(GRADLE_ARGS) :app:clean
