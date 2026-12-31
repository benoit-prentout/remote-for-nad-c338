#!/bin/sh
# Rewrites the package made by jpackage: it lists the exact libraries of the system it was built on, so that it would
# only install there. usage: deb.sh <in.deb> <out.deb>
set -eu
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
dpkg-deb -R "$1" "$dir/x"
sed -i \
  -e 's/^Depends:.*/Depends: libc6, libasound2 | libasound2t64, libfontconfig1, libfreetype6, libgl1, libstdc++6, libx11-6, libxext6, libxi6, libxrender1, libxtst6, xdg-utils, zlib1g/' \
  -e 's|^Maintainer:.*|Maintainer: Remote for NAD C 338 <https://github.com/benoit-prentout/remote-for-nad-c338>|' "$dir/x/DEBIAN/control"
dpkg-deb --root-owner-group -b "$dir/x" "$2"
