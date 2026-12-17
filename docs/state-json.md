# Format state.json

Lokasi: `/data/data/id.alfa.paradise/files/state.json` (ditulis atomik lewat `state.json.tmp`).

```json
{
  "version": 1,
  "updatedAt": 1765960000,
  "files": {
    "mmrm_test_module.ko": {
      "sha256": "…", "size": 477696, "mtime": 1765960000, "type": "ko",
      "origin": "app", "uploadedAt": 1765960000, "moduleName": "mmrm_test_module",
      "lastAction": "load", "lastResult": "SUCCESS", "lastErrorStage": null,
      "scriptModules": []
    }
  },
  "chains": [ { "name": "induk+anak", "order": ["induk.ko", "anak.ko"] } ]
}
```

Status: tidak ada entri → BARU; sha256 beda → DIGANTI; sama → TIDAK BERUBAH; entri ada tapi berkas hilang → DIHAPUS (sampai "Lupakan").
`scriptModules`: modul yang muncul di `/proc/modules` setelah skrip dijalankan; dipakai tombol Lepas untuk `.sh`.
