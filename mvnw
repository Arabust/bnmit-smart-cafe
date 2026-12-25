#!/usr/bin/env sh
# Minimal Maven Wrapper launcher for Linux / macOS (Apache Maven 3.9.16)
set -e

MVN_VERSION="3.9.16"
MVN_URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MVN_VERSION}/apache-maven-${MVN_VERSION}-bin.zip"
WRAPPER_DIR="${HOME}/.m2/wrapper/dists/apache-maven-${MVN_VERSION}"
MVN_HOME="${WRAPPER_DIR}/apache-maven-${MVN_VERSION}"

if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi

if [ ! -x "${MVN_HOME}/bin/mvn" ]; then
  echo "Downloading Apache Maven ${MVN_VERSION} to ${WRAPPER_DIR} ..."
  mkdir -p "${WRAPPER_DIR}"
  curl -fsSL "${MVN_URL}" -o "${WRAPPER_DIR}/maven.zip"
  unzip -q -o "${WRAPPER_DIR}/maven.zip" -d "${WRAPPER_DIR}"
  rm -f "${WRAPPER_DIR}/maven.zip"
fi

exec "${MVN_HOME}/bin/mvn" "$@"
