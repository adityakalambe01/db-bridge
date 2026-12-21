const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");

function sha256File(filePath) {
  const hash = crypto.createHash("sha256");
  hash.update(fs.readFileSync(filePath));
  return hash.digest("hex");
}

function buildChecksums(artifactDir) {
  if (!fs.existsSync(artifactDir) || !fs.statSync(artifactDir).isDirectory()) {
    throw new Error(`Artifact directory not found: ${artifactDir}`);
  }
  const entries = fs.readdirSync(artifactDir, { withFileTypes: true })
    .filter((entry) => entry.isFile())
    .sort((a, b) => a.name.localeCompare(b.name));
  return entries.map((entry) => {
    const fullPath = path.join(artifactDir, entry.name);
    const stat = fs.statSync(fullPath);
    return {
      file: entry.name,
      bytes: stat.size,
      sha256: sha256File(fullPath)
    };
  });
}

function buildSbom(packageJsonPath) {
  const pkg = JSON.parse(fs.readFileSync(packageJsonPath, "utf8"));
  const deps = { ...(pkg.dependencies ?? {}), ...(pkg.devDependencies ?? {}) };
  const components = Object.entries(deps)
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([name, version]) => ({
      type: "library",
      name,
      version: String(version)
    }));
  return {
    bomFormat: "CycloneDX",
    specVersion: "1.5",
    version: 1,
    metadata: {
      timestamp: new Date().toISOString(),
      component: {
        type: "application",
        name: pkg.name,
        version: pkg.version
      }
    },
    components
  };
}

function main() {
  const artifactDir = process.argv[2] ?? path.join(__dirname, "..", "dist");
  const packageJsonPath = process.argv[3] ?? path.join(__dirname, "..", "package.json");
  const output = {
    generatedAt: new Date().toISOString(),
    artifacts: buildChecksums(artifactDir),
    sbom: buildSbom(packageJsonPath)
  };
  process.stdout.write(`${JSON.stringify(output, null, 2)}\n`);
}

if (require.main === module) {
  main();
}

module.exports = { sha256File, buildChecksums, buildSbom };
