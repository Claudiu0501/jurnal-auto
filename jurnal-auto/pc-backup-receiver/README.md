# JurnalAuto PC backup receiver

1. Install Python 3.
2. Run:

```bash
python3 jurnalauto_backup_server.py
```

The script listens on UDP 48765 and HTTP 48766, then saves files to `~/Documents/JurnalAuto Backup/`.

Optional:

```bash
python3 jurnalauto_backup_server.py --dir "/path/to/folder" --key "jurnalauto-backup"
```

Leave the window open while the phone is on the same home Wi-Fi.
