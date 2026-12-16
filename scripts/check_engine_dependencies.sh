#!/usr/bin/env sh
set -eu

TREE="$(mvn -q -pl engine dependency:tree -Dscope=compile)"
if printf '%s\n' "$TREE" | grep -Eiq 'spring|postgres|mysql|mongo|electron|jdbc'; then
    echo "Engine dependency boundary violation: framework or connector dependency found." >&2
    exit 1
fi
echo "Engine dependency boundary check passed."
