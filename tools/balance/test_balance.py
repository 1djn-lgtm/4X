import importlib.util
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("simulate.py")
SPEC = importlib.util.spec_from_file_location("empire_balance", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(MODULE)


class BalanceTests(unittest.TestCase):
    def test_rules_are_monotonic(self):
        rules = MODULE.load_rules()
        costs = [row["science"] for row in rules["research"]]
        self.assertEqual(costs, sorted(set(costs)))

    def test_two_city_economy_advances(self):
        result = MODULE.simulate(MODULE.load_rules(), cities=2, turns=60)
        self.assertGreater(result["gold"], 50)
        self.assertGreater(result["science"], 0)
        self.assertGreaterEqual(len(result["technologies"]), 3)

    def test_population_has_cap(self):
        result = MODULE.simulate(MODULE.load_rules(), cities=3, turns=200)
        self.assertLessEqual(result["population"], 18)


if __name__ == "__main__":
    unittest.main()
