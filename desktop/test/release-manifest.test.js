const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { buildChecksums, buildSbom } = require("../scripts/generate-release-manifest.js");

test("generates deterministic SHA-256 checksums and CycloneDX SBOM", () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "dbbridge-release-"));
  try {
    const sample = path.join(tmpDir, "main.js");
    fs.writeFileSync(sample, "console.log('ok');\n", "utf8");
    const expectedHash = crypto.createHash("sha256").update("console.log('ok');\n").digest("hex");

    const checksums = buildChecksums(tmpDir);
    assert.equal(checksums.length, 1);
    assert.equal(checksums[0].file, "main.js");
    assert.equal(checksums[0].sha256, expectedHash);

    const pkgPath = path.join(tmpDir, "package.json");
    fs.writeFileSync(pkgPath, JSON.stringify({
      name: "dbbridge-desktop",
      version: "0.1.0",
      devDependencies: { electron: "45.7.0", typescript: "^5.9.3" }
    }), "utf8");
    const sbom = buildSbom(pkgPath);
    assert.equal(sbom.bomFormat, "CycloneDX");
    assert.equal(sbom.metadata.component.name, "dbbridge-desktop");
    assert.equal(sbom.components.length, 2);

    assert.throws(() => buildChecksums(path.join(tmpDir, "missing")));
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
