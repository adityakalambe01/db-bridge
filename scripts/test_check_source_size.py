import tempfile
import unittest
from pathlib import Path
import check_source_size


class SourceSizeTest(unittest.TestCase):
    def test_accepts_250_and_rejects_251(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            accepted = root / "Accepted.java"
            rejected = root / "Rejected.java"
            accepted.write_text("x\n" * 250)
            rejected.write_text("x\n" * 251)
            violations = check_source_size.find_violations(root)
            self.assertFalse(any(path == accepted.relative_to(root)
                                 for path, _ in violations))
            self.assertTrue(any(path == rejected.relative_to(root)
                                for path, _ in violations))

    def test_checks_sql_properties_and_excludes_generated_files(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name in (
                "migration.sql",
                "application.properties",
                "connector.config.js",
            ):
                path = root / name
                path.write_text("x\n" * 251)
            for name in ("pnpm-lock.yaml", "npm-shrinkwrap.json", "yarn.lock"):
                path = root / name
                path.write_text("x\n" * 251)
            generated = root / "target" / "Generated.java"
            generated.parent.mkdir()
            generated.write_text("x\n" * 251)
            violations = check_source_size.find_violations(root)
            offending = {path.name for path, _ in violations}
            self.assertIn("migration.sql", offending)
            self.assertIn("application.properties", offending)
            self.assertIn("connector.config.js", offending)
            self.assertNotIn("pnpm-lock.yaml", offending)
            self.assertNotIn("npm-shrinkwrap.json", offending)
            self.assertNotIn("yarn.lock", offending)
            self.assertNotIn("Generated.java", offending)


if __name__ == "__main__":
    unittest.main()
