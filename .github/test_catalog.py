"""Exercise the publisher against a disposable catalog after Gradle releaseJars."""

import json
from pathlib import Path
import tempfile
import unittest

import catalog


class CatalogTest(unittest.TestCase):
    def test_nested_release_and_repeat(self):
        # CI builds one line per job, so test the ones that are there.
        built = [line for line in catalog.lines() if (catalog.ROOT / "build/release" / line).is_dir()]
        self.assertTrue(built, "Run ./gradlew releaseJars first")
        for line in built:
            with self.subTest(line):
                self.check(line)

    def check(self, line):
        props, jars = catalog.validate(line)
        mc = props["minecraftVersion"]
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "mods").mkdir()
            (root / "README.md").write_text(
                "| Mod | What it does | Minecraft | Loaders | Latest |\n|---|---|---|---|---|\n")
            catalog.publish(root, props, jars)
            mod = root / "mods/lockbox"
            self.assertFalse((root / "lockbox").exists())
            self.assertIn("[Lockbox](mods/lockbox/)", (root / "README.md").read_text())
            self.assertIn("(../../README.md#fabric-or-neoforge)", (mod / "README.md").read_text())
            requirements = json.loads((mod / "mod.json").read_text())["requirements"][mc]
            self.assertEqual(set(requirements), {"fabric", "neoforge"})
            newest = props.get("newestMinecraftVersion")
            self.assertEqual(json.loads((mod / "mod.json").read_text()).get("worksOn", {}), {mc: [newest]} if newest else {})
            self.assertIn(f"Works on Minecraft {catalog.supported(props)}.", (mod / mc / "README.md").read_text())
            for jar in jars:
                self.assertEqual((mod / mc / jar.name).read_bytes(), jar.read_bytes())
                self.assertIn(f"({mc}/{jar.name}?raw=1)", (mod / "README.md").read_text())
                self.assertIn(f"({jar.name}?raw=1)", (mod / mc / "README.md").read_text())

            def snapshot():
                return {p: p.read_bytes() for p in root.rglob("*") if p.is_file()}

            before = snapshot()
            catalog.publish(root, props, jars)
            self.assertEqual(snapshot(), before)
            (mod / mc / jars[-1].name).write_bytes(b"different release")
            before = snapshot()
            with self.assertRaisesRegex(SystemExit, "Refusing to overwrite"):
                catalog.publish(root, props, jars)
            self.assertEqual(snapshot(), before)


if __name__ == "__main__":
    unittest.main()
