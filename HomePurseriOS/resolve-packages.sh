#!/bin/bash
# Resolves Swift Package Manager dependencies into the SourcePackages directory
# used by the current Xcode/xcodebuild invocation.
#
# Called from the Xcode scheme BuildAction pre-action so that packages are
# always available regardless of which DerivedData path Android Studio's Apple
# plugin has chosen for this build.

if [ -z "$BUILD_ROOT" ] || [ -z "$PROJECT_FILE_PATH" ]; then
  echo "warning: resolve-packages.sh: BUILD_ROOT or PROJECT_FILE_PATH not set. Skipping."
  exit 0
fi

# BUILD_ROOT = {DerivedData}/{ProjectHash}/Build
# SourcePackages = {DerivedData}/{ProjectHash}/SourcePackages
PACKAGES_DIR="$(dirname "$BUILD_ROOT")/SourcePackages"
mkdir -p "$PACKAGES_DIR"

echo "Resolving SPM packages to: $PACKAGES_DIR"

xcodebuild \
  -resolvePackageDependencies \
  -project "$PROJECT_FILE_PATH" \
  -scheme "HomePurser Debug" \
  -clonedSourcePackagesDirPath "$PACKAGES_DIR" || true

