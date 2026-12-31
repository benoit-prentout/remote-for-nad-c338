#!/bin/sh
# Rewrites the package made by jpackage, which would only install on the very system it was built on:
# - it lists the exact libraries of that system as dependencies;
# - its scripts add the menu entry with a tool that fails without a desktop. The entry is now an ordinary file, no script.
# usage: deb.sh <in.deb> <out.deb>
set -eu
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
dpkg-deb -R "$1" "$dir/x"
sed -i \
  -e 's/^Depends:.*/Depends: libc6, libasound2 | libasound2t64, libfontconfig1, libfreetype6, libgl1, libstdc++6, libx11-6, libxext6, libxi6, libxrender1, libxtst6, xdg-utils, zlib1g/' \
  -e 's|^Maintainer:.*|Maintainer: Remote for NAD C 338 <https://github.com/benoit-prentout/remote-for-nad-c338>|' "$dir/x/DEBIAN/control"
rm -f "$dir"/x/DEBIAN/preinst "$dir"/x/DEBIAN/postinst "$dir"/x/DEBIAN/prerm "$dir"/x/DEBIAN/postrm
mkdir -p "$dir/x/usr/share/applications"
mv "$dir"/x/opt/remote-for-nad-c338/lib/*.desktop "$dir/x/usr/share/applications/remote-for-nad-c338.desktop"
dpkg-deb --root-owner-group -b "$dir/x" "$2"
