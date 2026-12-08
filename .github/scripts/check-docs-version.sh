#!/usr/bin/env bash
#
# Checks that the documentation names the version of the release that publishes it.
#
# The version of the site and the install snippets are literal strings: Laika does not substitute anything inside a
# code block, so they cannot be derived from the tag. This check turns a forgotten bump into a failed release instead
# of a published site that names another version.
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "usage: $0 <version>"
  exit 2
fi

version="${1#v}"
docs="dixtra-microsite/docs/docs"

pinned="$(grep -Eo 'DocsVersion = "[^"]+"' dixtra-microsite/build.sbt | grep -Eo '"[^"]+"' | tr -d '"' || true)"
if [ "$pinned" != "$version" ]; then
  echo "dixtra-microsite/build.sbt names the version '$pinned', not '$version'"
  exit 1
fi

for page in usage.md sbt-plugin.md library.md; do
  declared="$(grep -Eo '"[0-9]+\.[0-9]+\.[0-9]+[^"]*"' "$docs/$page" | tr -d '"' | sort -u | paste -sd ' ' - || true)"
  if [ "$declared" != "$version" ]; then
    echo "$docs/$page installs '$declared', not '$version'"
    exit 1
  fi
done

echo "the documentation names the version $version"
