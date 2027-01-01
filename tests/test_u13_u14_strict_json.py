import pytest

from lan_p2p_core import _validate_json_depth, decode_packet


@pytest.mark.parametrize("wire", [
    b'{"v":2,"v":2}',
    b'{"v":2,"\\u0076":2}',
    b"{'v':2}",
    b'{"v":2/*comment*/}',
    b'{"v":2} trailing',
    b'{"v":NaN}',
    b'{"v":Infinity}',
])
def test_decode_packet_rejects_duplicate_or_nonstandard_json(wire):
    with pytest.raises(ValueError):
        decode_packet(wire, "test-secret")


def test_json_depth_limit_accepts_sixteen_container_levels():
    nested = "leaf"
    for _ in range(15):
        nested = [nested]
    _validate_json_depth({"nested": nested}, max_depth=16)


def test_json_depth_limit_rejects_seventeen_container_levels():
    nested = "leaf"
    for _ in range(16):
        nested = [nested]
    with pytest.raises(ValueError, match="nesting depth"):
        _validate_json_depth({"nested": nested}, max_depth=16)


def test_decode_packet_rejects_over_depth_before_schema_or_authentication():
    nested = "null"
    for _ in range(16):
        nested = "[" + nested + "]"
    wire = ('{"v":2,"nested":' + nested + '}').encode("utf-8")
    with pytest.raises(ValueError, match="nesting depth"):
        decode_packet(wire, "test-secret")
