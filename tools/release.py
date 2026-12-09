#!/usr/bin/env python3
"""一键发版：校验 -> 打 tag -> push -> 新建 Release -> 上传 APK。

发版约定（改脚本前先读，这几条是踩过坑换来的）：

1. 每次发布都用**新的** tag + **新的** Release，绝不覆盖旧 Release 的资产。
   覆盖会让「v1.0.0 的下载」变成「今天的包」：历史版本无法回溯，用户报的
   bug 也对不上源码。
2. tag 必须打在 APK 所用的那个提交上。app/build.gradle 从 tag 推导 versionName，
   所以 tag 名就是用户「关于」页里看到的版本号。
3. 资产名保持 ASCII（chunjinyuedu-full.apk / chunjinyuedu-compact.apk）。
   GitHub 会把中文资产名清洗成 `_.apk`，两个中文名还会互相覆盖（422）。
4. 先上传、再确认大小，最后打印链接；失败时不要删旧 Release。

用法：
    python tools/release.py 1.1.0 --full 纯净阅读_完整版.apk --compact 纯净阅读_精简版.apk
    python tools/release.py 1.1.0 --tag-only          # 只打标签，不发 Release
    python tools/release.py 1.1.0 --notes notes.md    # 自定义 Release 正文
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

REPO = "pure-reader/chunjinyuedu"
DEFAULT_ASSETS = [
    ("full", "chunjinyuedu-full.apk", "完整版 · 约 45 MB · 功能最全"),
    ("compact", "chunjinyuedu-compact.apk", "精简版 · 约 21 MB · R8 压缩"),
]
# 本机直连 GitHub API 可用；需要代理时设置 RELEASE_PROXY=http://127.0.0.1:7897
PROXY = os.environ.get("RELEASE_PROXY") or None
# git 走代理时要用 openssl 后端：Windows 默认 schannel 会因吊销检查失败报 CRYPTO_E_REVOCATION_OFFLINE。
# 端口按本机 Clash 约定，换端口时改环境变量 RELEASE_GIT_PROXY 即可。
GIT_PROXY = os.environ.get("RELEASE_GIT_PROXY", "http://127.0.0.1:7897")


def say(msg: str) -> None:
    print(msg, flush=True)


def _git_args(args: list[str]) -> list[str]:
    base = ["git"]
    if GIT_PROXY:
        base += [
            "-c", f"http.proxy={GIT_PROXY}",
            "-c", f"https.proxy={GIT_PROXY}",
            "-c", "http.sslBackend=openssl",
        ]
    return base + args


def run(cmd: list[str], check: bool = True) -> str:
    """执行命令；git 命令先试代理、失败再试直连，两者都失败才报错。"""
    attempts = [cmd]
    if cmd and cmd[0] == "git" and GIT_PROXY:
        attempts = [_git_args(cmd[1:]), cmd]
    last = None
    for c in attempts:
        p = subprocess.run(c, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if p.returncode == 0:
            return p.stdout.strip()
        last = p
        if not check:
            break
    if check and last:
        raise SystemExit(f"命令失败: {' '.join(cmd)}\n{last.stdout}{last.stderr}")
    return last.stdout.strip() if last else ""


def github_token() -> str:
    out = subprocess.run(
        ["git", "credential", "fill"],
        input="protocol=https\nhost=github.com\n\n",
        capture_output=True,
        text=True,
    ).stdout
    for line in out.splitlines():
        if line.startswith("password="):
            return line.split("=", 1)[1]
    raise SystemExit("未取到 GitHub 凭据，先执行 git push 让凭据助手缓存一次")


def api(method: str, url: str, payload=None, raw: bytes | None = None, ctype: str | None = None):
    data = raw if raw is not None else (json.dumps(payload).encode() if payload is not None else None)
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Authorization", "Bearer " + TOKEN)
    req.add_header("Accept", "application/vnd.github+json")
    req.add_header("X-GitHub-Api-Version", "2022-11-28")
    if data is not None:
        req.add_header("Content-Type", ctype or "application/json")
    opener = urllib.request.build_opener(
        urllib.request.ProxyHandler({"http": PROXY, "https": PROXY}) if PROXY else urllib.request.ProxyHandler({})
    )
    try:
        with opener.open(req, timeout=180) as resp:
            body = resp.read()
            return json.loads(body) if body else {}
    except urllib.error.HTTPError as e:
        detail = e.read().decode("utf-8", "replace")
        raise SystemExit(f"GitHub API {method} {url} -> {e.code}\n{detail}")


def sha256(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def auto_notes(version: str) -> str:
    prev = run(["git", "describe", "--tags", "--abbrev=0", "HEAD"], check=False)
    log = run(["git", "log", "--no-merges", "--pretty=- %s", f"{prev}..HEAD"], check=False) if prev else ""
    lines = [l for l in log.splitlines() if l.strip()]
    body = "\n".join(lines) if lines else "- 常规优化"
    return f"""## 纯净阅读 v{version}

### 本次变更
{body}

### 安装包
| 版本 | 资产 | 体积 | 说明 |
| :--- | :--- | :--- | :--- |
| 完整版（推荐） | `chunjinyuedu-full.apk` | 约 45 MB | 不启用 R8，兼容性最好 |
| 精简版 | `chunjinyuedu-compact.apk` | 约 21 MB | R8 + 资源压缩，体积小约 58% |

覆盖安装保留书架、书源与阅读进度；精简版若有个别书源异常，直接覆盖装回完整版即可。
"""


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("version", help="版本号，如 1.1.0（不要带 v 前缀）")
    ap.add_argument("--full", help="完整版 APK 路径")
    ap.add_argument("--compact", help="精简版 APK 路径")
    ap.add_argument("--notes", help="Release 正文 markdown 文件")
    ap.add_argument("--tag-only", action="store_true", help="只打 tag 并推送，不建 Release")
    ap.add_argument("--allow-dirty", action="store_true", help="允许工作区有未提交改动")
    ap.add_argument("--allow-moved", action="store_true", help="允许 tag 不在 HEAD（回溯给旧提交打标签）")
    args = ap.parse_args()

    if not re.fullmatch(r"\d+\.\d+\.\d+", args.version):
        raise SystemExit("版本号需形如 1.1.0")
    tag = "v" + args.version

    # --- 1. 前置校验：工作区干净、tag 未占用、HEAD 就是被打标签的提交 ---
    if not args.allow_dirty and run(["git", "status", "--porcelain"]):
        raise SystemExit("工作区有未提交改动，先提交再发版（或加 --allow-dirty）")

    head = run(["git", "rev-parse", "--short", "HEAD"])
    tag_commit = run(["git", "rev-list", "-n", "1", tag], check=False)
    head_commit = run(["git", "rev-parse", "HEAD"])
    tagged_here = bool(tag_commit) and tag_commit == head_commit

    if tag_commit and not tagged_here:
        raise SystemExit(f"tag {tag} 已存在且指向别的提交，不能复用；换一个版本号")
    if not tag_commit and run(["git", "ls-remote", "--tags", "origin", f"refs/tags/{tag}"]):
        raise SystemExit(f"远端已存在 tag {tag}")

    say(f"[1/5] 目标提交 {head}，{'沿用已存在标签' if tagged_here else '准备打标签'} {tag}")

    # --- 2. 打 annotated tag 并推送 ---
    notes = open(args.notes, encoding="utf-8").read() if args.notes else auto_notes(args.version)
    if tagged_here:
        say(f"[2/5] 标签 {tag} 已指向当前提交，跳过创建（保证 APK 与标签同源）")
    else:
        run(["git", "tag", "-a", tag, "-m", f"纯净阅读 {tag}"])
        run(["git", "push", "origin", tag])
        say(f"[2/5] 已推送标签 {tag}")

    if args.tag_only:
        say("只打标签模式，结束")
        return

    # --- 3. 新建 Release（永远 POST 新对象，不改旧 Release） ---
    assets = []
    for key, name, desc in DEFAULT_ASSETS:
        path = getattr(args, key)
        if path:
            if not os.path.isfile(path):
                raise SystemExit(f"找不到 APK: {path}")
            assets.append((name, desc, path))
    if not assets:
        raise SystemExit("至少要给一个 --full 或 --compact")

    release = api(
        "POST",
        f"https://api.github.com/repos/{REPO}/releases",
        {
            "tag_name": tag,
            "name": f"纯净阅读 {tag}",
            "body": notes,
            "draft": False,
            "prerelease": False,
        },
    )
    rid = release["id"]
    upload_url = release["upload_url"].split("{")[0]
    say(f"[3/5] 已创建 Release {rid} -> {release['html_url']}")

    # --- 4. 逐个上传并校验大小 ---
    for name, _desc, path in assets:
        size = os.path.getsize(path)
        url = upload_url + "?" + urllib.parse.urlencode({"name": name})
        for attempt in range(1, 4):
            try:
                with open(path, "rb") as f:
                    payload = f.read()
                info = api("POST", url, raw=payload, ctype="application/vnd.android.package-archive")
                got = info.get("size", 0)
                if got != size:
                    raise SystemExit(f"{name} 上传后大小不符：本地 {size} / 远端 {got}")
                say(f"[4/5] 已上传 {name}  {size / 1048576:.2f} MB  sha256={sha256(path)[:16]}…")
                break
            except SystemExit:
                if attempt == 3:
                    raise
                say(f"      上传 {name} 失败，重试 {attempt}/3")
                time.sleep(3 * attempt)

    # --- 5. 汇总 ---
    say(f"[5/5] 完成：{release['html_url']}")
    say("      资产直链：")
    for name, _d, _p in assets:
        say(f"        https://github.com/{REPO}/releases/download/{tag}/{name}")


if __name__ == "__main__":
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass
    TOKEN = github_token()
    main()
