"""Bounded Rescue2 diagnostic log upload decoding regression tests."""
import ast
import gzip
import io
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "server2.py"


def _load_decoder():
    source = SOURCE.read_text(encoding="utf-8")
    tree = ast.parse(source, filename=str(SOURCE))
    node = next(
        item for item in tree.body
        if isinstance(item, ast.FunctionDef)
        and item.name == "_decode_uploaded_log_body"
    )
    module = ast.Module(body=[node], type_ignores=[])
    namespace = {
        "gzip": gzip,
        "io": io,
        "HTTP_MAX_LOG_UPLOAD_BYTES": 32 * 1024 * 1024,
    }
    exec(compile(module, str(SOURCE), "exec"), namespace)
    return namespace["_decode_uploaded_log_body"]


class BoundedLogUploadDecodeTests(unittest.TestCase):
    def setUp(self):
        self.decode = _load_decoder()

    def test_plain_text_log_is_preserved(self):
        payload = b"device log\\nsecond line\\n"
        self.assertEqual(self.decode(payload), payload)

    def test_valid_gzip_log_is_decoded(self):
        payload = b"device log\\n" * 100
        self.assertEqual(self.decode(gzip.compress(payload)), payload)

    def test_plain_body_over_limit_is_rejected(self):
        with self.assertRaises(OverflowError):
            self.decode(b"x" * 9, max_output_bytes=8)

    def test_gzip_expansion_over_limit_is_rejected(self):
        compressed = gzip.compress(b"A" * 100_000)
        with self.assertRaises(OverflowError):
            self.decode(compressed, max_output_bytes=1024)

    def test_truncated_or_corrupt_gzip_is_not_treated_as_plain_text(self):
        compressed = gzip.compress(b"valid log")
        with self.assertRaises((gzip.BadGzipFile, EOFError, OSError)):
            self.decode(compressed[:-5])

    def test_gzip_output_at_limit_is_accepted(self):
        payload = b"B" * 1024
        self.assertEqual(
            self.decode(gzip.compress(payload), max_output_bytes=1024),
            payload,
        )


if __name__ == "__main__":
    unittest.main()
