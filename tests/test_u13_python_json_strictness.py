import json
import unittest


class U13PythonJsonStrictnessTests(unittest.TestCase):
    def test_python_rejects_trailing_garbage_after_object(self):
        with self.assertRaises(json.JSONDecodeError):
            json.loads('{"type":"chat.message"} trailing-garbage')

    def test_python_rejects_single_quoted_nonstandard_json(self):
        with self.assertRaises(json.JSONDecodeError):
            json.loads("{'type':'chat.message'}")


if __name__ == "__main__":
    unittest.main()
