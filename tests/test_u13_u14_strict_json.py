import unittest

from lan_p2p_core import _validate_json_depth, decode_packet


class StrictJsonProtocolTests(unittest.TestCase):
    def test_decode_packet_rejects_duplicate_or_nonstandard_json(self):
        invalid_wires = (
            b'{"v":2,"v":2}',
            b'{"v":2,"\\u0076":2}',
            b"{'v':2}",
            b'{"v":2/*comment*/}',
            b'{"v":2} trailing',
            b'{"v":NaN}',
            b'{"v":Infinity}',
        )
        for wire in invalid_wires:
            with self.subTest(wire=wire):
                with self.assertRaises(ValueError):
                    decode_packet(wire, "test-secret")

    def test_json_depth_limit_accepts_sixteen_container_levels(self):
        nested = "leaf"
        for _ in range(15):
            nested = [nested]
        _validate_json_depth({"nested": nested}, max_depth=16)

    def test_json_depth_limit_rejects_seventeen_container_levels(self):
        nested = "leaf"
        for _ in range(16):
            nested = [nested]
        with self.assertRaisesRegex(ValueError, "nesting depth"):
            _validate_json_depth({"nested": nested}, max_depth=16)

    def test_decode_packet_rejects_over_depth_before_schema_or_authentication(self):
        nested = "null"
        for _ in range(16):
            nested = "[" + nested + "]"
        wire = ('{"v":2,"nested":' + nested + '}').encode("utf-8")
        with self.assertRaisesRegex(ValueError, "nesting depth"):
            decode_packet(wire, "test-secret")


if __name__ == "__main__":
    unittest.main()
