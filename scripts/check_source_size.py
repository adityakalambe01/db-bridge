#!/usr/bin/env python3
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
LIMIT = 250
EXTENSIONS = {
    ".java", ".ts", ".tsx", ".mts", ".cts", ".js", ".jsx", ".mjs", ".cjs",
    ".css", ".py", ".sh",
    ".xml", ".json", ".yaml", ".yml", ".sql", ".properties"
}
EXCLUDED = {
    ".git", "node_modules", "target", "build", ".next", ".docusaurus",
    "dist", "vendor"
}


def should_check(path):
    if any(part in EXCLUDED for part in path.parts):
        return False
    if path.suffix not in EXTENSIONS:
        return False
    if path.name.endswith(".lock") or path.name in {"package-lock.json"}:
        return False
    if path.name.endswith(".config.js"):
        return False
    return True


def count_lines(path):
    with path.open("rb") as source:
        return sum(1 for _ in source)


def find_violations(root):
    violations = []
    for path in sorted(root.rglob("*")):
        if path.is_file() and should_check(path.relative_to(root)):
            count = count_lines(path)
            if count > LIMIT:
                violations.append((path.relative_to(root), count))
    return violations


if __name__ == "__main__":
    violations = find_violations(ROOT)
    if violations:
        for path, count in violations:
            print(f"{path}: {count} lines (maximum {LIMIT})", file=sys.stderr)
        sys.exit(1)
    print(f"Source-size check passed ({LIMIT}-line maximum).")
