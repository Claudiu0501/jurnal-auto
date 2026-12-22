#!/usr/bin/env python3
"""Decode-check for the JurnalAuto PC backup receiver."""

import base64
import tempfile
import unittest
from pathlib import Path

from jurnalauto_backup_server import BackupStore


class BackupReceiverTest(unittest.TestCase):
    def test_saves_pdf_from_base64(self) -> None:
        pdf_bytes = b"%PDF-1.4 test-koerebog"
        payload = {
            "backupJson": {"format": "jurnalauto-backup", "trips": []},
            "danishCsv": "Korebog\n",
            "danishPdfBase64": base64.b64encode(pdf_bytes).decode("ascii"),
        }
        with tempfile.TemporaryDirectory() as tmp:
            store = BackupStore(Path(tmp), "jurnalauto-backup")
            result = store.save(payload)
            dated = Path(result["pdf"])
            latest = Path(tmp) / "Koerebog_latest.pdf"
            self.assertTrue(dated.exists())
            self.assertTrue(latest.exists())
            self.assertEqual(dated.read_bytes(), pdf_bytes)
            self.assertEqual(latest.read_bytes(), pdf_bytes)
            self.assertTrue(result["pdf"].endswith(".pdf"))


if __name__ == "__main__":
    unittest.main()
