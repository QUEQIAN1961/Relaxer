"""Export only the song metadata of playlists pinned in Relaxer for Windows."""
import argparse
import json
import re
import sqlite3
from pathlib import Path


def export(database, destination):
    fields = ("id", "title", "artist", "album", "albumId", "audioId", "duration", "cover",
              "thumbnail", "requiresSubscription")
    db = sqlite3.connect(database.resolve().as_uri() + "?mode=ro", uri=True)
    try:
        row = db.execute("SELECT value FROM settings WHERE key = ?", ("online.kugou.pinned",)).fetchone()
    finally:
        db.close()
    records = json.loads(row[0])[0] if row else {}
    result = []
    for item in records.values():
        info = item.get("playlist", {})
        songs = []
        for song in item.get("songs", []):
            if song.get("provider", "kugou") != "kugou" or not song.get("title"):
                continue
            if not re.fullmatch("[0-9a-fA-F]{32}", str(song.get("id", ""))):
                continue
            entry = {k: song[k] for k in fields if k in song}
            entry["kugouHashes"] = {k: v for k, v in (song.get("kugouHashes") or {}).items()
                                     if k in ("standard", "exhigh", "lossless", "hires")
                                     and re.fullmatch("[0-9a-fA-F]{32}", str(v))}
            songs.append(entry)
        if not songs:
            continue
        name = info.get("name") or "酷狗歌单"
        safe = re.sub(r'[<>:"/\\|?*\x00-\x1f]', "_", name)[:60].strip(". ")
        destination.mkdir(parents=True, exist_ok=True)
        path = destination / f"酷狗-{safe}.json"
        index = 1
        while path.exists():
            index += 1
            path = destination / f"酷狗-{safe}-{index}.json"
        with path.open("x", encoding="utf-8") as out:
            json.dump({"playlist": {"provider": "kugou", "name": name}, "songs": songs},
                      out, ensure_ascii=False, separators=(",", ":"))
        result.append(path)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("database", type=Path, nargs="?")
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    if args.database:
        paths = export(args.database, args.out or Path.cwd() / "酷狗歌单")
        print(f"已导出{len(paths)}张歌单")
        return
    from tkinter import Tk, filedialog, messagebox
    root = Tk()
    root.withdraw()
    selected = filedialog.askopenfilename(title="选择Relaxer桌面版数据目录中的relaxer.sqlite",
                                           filetypes=[("Relaxer", "*.sqlite")])
    if not selected:
        return
    folder = filedialog.askdirectory(title="选择存放歌单JSON文件的目录")
    if not folder:
        return
    try:
        paths = export(Path(selected), Path(folder))
        message = (f"已导出{len(paths)}张歌单。把JSON文件传到手机，进入酷狗个人主页，点「导入桌面歌单」。"
                   if paths else "未找到曲目。请先在桌面版固定酷狗歌单并打开歌单加载歌曲。")
        messagebox.showinfo("Relaxer", message)
    except (OSError, sqlite3.Error, ValueError, TypeError, IndexError, AttributeError):
        messagebox.showerror("Relaxer", "导出失败，请检查所选资料文件及保存位置。")


if __name__ == "__main__":
    main()
