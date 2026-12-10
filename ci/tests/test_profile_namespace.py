"""Active profile validator rejects stale module names without breaking pinned recovery."""
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from performance.prepare_profiles import LEGACY_OWNED, read_rules


class ProfileNamespaceTest(unittest.TestCase):
    def test_active_rules_reject_old_namespace_and_both_module_suffix_forms(self):
        with tempfile.TemporaryDirectory() as tmp:
            profile = Path(tmp) / "baseline-prof.txt"
            current = "SPLcom/libellaro/shared/Reader;->read$Libellaro_shared()V"
            for stale in (
                "SPLcom/andreyceilings/shared/Reader;->read()V",
                "SPLcom/libellaro/shared/Reader;->read$AndreyCeilings_shared()V",
                "SPLcom/libellaro/shared/Reader;->read$AndreyCeilings_shared$default()V",
            ):
                with self.subTest(stale=stale):
                    profile.write_text(current + "\n" + stale + "\n", encoding="utf-8")
                    with self.assertRaisesRegex(ValueError, "Stale Android namespace or module name"):
                        read_rules(profile)
            default = "SPLcom/libellaro/shared/Reader;->read$Libellaro_shared$default()V"
            profile.write_text(current + "\n" + default + "\n", encoding="utf-8")
            self.assertEqual(len(read_rules(profile)[1]), 2)

    def test_historical_recovery_still_accepts_old_descriptors(self):
        with tempfile.TemporaryDirectory() as tmp:
            profile = Path(tmp) / "baseline-prof.txt"
            old = "SPLcom/andreyceilings/shared/Reader;->read$AndreyCeilings_shared$default()V"
            profile.write_text(old + "\n", encoding="utf-8")
            self.assertEqual(len(read_rules(profile, LEGACY_OWNED)[1]), 1)


if __name__ == "__main__":
    unittest.main()
