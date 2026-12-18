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
      "scriptModules": [],
      "lastRunAt": 0,
      "nodes": []
    }
  },
  "chains": [ { "name": "induk+anak", "order": ["induk.ko", "anak.ko"] } ]
}
```

Status: tidak ada entri → BARU; sha256 beda → DIGANTI; sama → TIDAK BERUBAH; entri ada tapi berkas hilang → DIHAPUS (sampai "Lupakan").
`scriptModules`: modul yang muncul di `/proc/modules` setelah skrip dijalankan; dipakai tombol Lepas untuk `.sh`.

`lastRunAt`: detik epoch skrip terakhir sukses dijalankan (0 = belum/tidak diketahui).

`nodes` (v2.0): jalur `/dev` / `/proc` yang muncul saat berkas ini dimulai; dibaca juga oleh jembatan (`docs/bridge.md`).
