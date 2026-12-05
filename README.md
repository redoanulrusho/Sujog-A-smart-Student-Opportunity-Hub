# eBPF Android Detect — Project Handover

**Project:** Attribution-Aware Kernel Telemetry for On-Device Android Malware Detection
**Team:** Mahabubul Alam, Md. Redoanul Karim · **Supervisor:** Dr. Sk. Imran Hossain (CSE, KUET)
**Status as of:** Oct 9, 2026 · **Plan position:** end of Phase 0 / start of Phase 1 (about one week ahead)

---

## 1. What this project is (one paragraph)

Android apps rarely do sensitive things themselves. They ask **system services** (over Binder IPC) to do it for them, and the service then acts under its **own** identity (UID 1000 = system). A kernel monitor that blames actions on the UID that executed them therefore assigns much of the dangerous behaviour to `system_server`, not to the app that caused it. This is the **attribution gap**. We measure it, close it with **eBPF-based Binder causal attribution**, and build an on-device ML detector on top.

Full documents (ask Mahabubul for the links): Research Blueprint, Research Execution Plan, Feasibility Study.

---

## 2. What was done (Oct 8–9)

| # | Work | Result |
|---|---|---|
| 1 | Created a rooted virtual research phone | Android 14 (API 34), **Google APIs** x86_64 image, rooted with `adb root` |
| 2 | Kernel audit | Kernel `6.1.23-android14` GKI; BTF ✔, eBPF ✔, kprobes ✔, `raw_syscalls` ✔, **Binder tracepoints ✔**; per-syscall tracepoints ✘, BPF-LSM ✘; SELinux enforcing |
| 3 | Linux build environment | WSL2 Ubuntu 24.04 · clang 18.1.3 · libbpf 1.8 (static) · bpftool 7.8.0 |
| 4 | Kernel header | `bpf/vmlinux.h` generated from the phone's own BTF (`bpf/vmlinux.btf`) |
| 5 | **First eBPF program** | Links every app Binder request to the service thread that receives it |
| 6 | **First test data** | `run1_binder_links.txt`: 4,093 app→service links in 30 s |
| 7 | Lab notebook | `docs/lab-notebook.md` |

**Feasibility Spike 1: PASSED.** The core mechanism of the research works on a real Android kernel.

---

## 3. First results (Run 1, 30 s of normal phone use)

**Where app requests were handled:**

| Receiver | UID | Requests | Share |
|---|---|---|---|
| `system_server` (pid 596) | 1000 | 3,040 | ~74% |
| Graphics compositor (pid 431) | 1000 | 772 | ~19% |
| Radio service (pid 1478) | 1001 | 16 | <1% |
| Other apps | 10xxx | rest | ~3–4% |

➡ **About 93–94% of app Binder requests were handled under system UIDs.**

**Top senders:** permissioncontroller (10185) 2,061 · launcher (10169) 521 · systemui (10168) 467 · Google Play services + GSF, *shared UID* (10129) 466 · Chrome (10149) 165.

**Caveat:** this measures request *volume*, not yet the attribution gap. The gap needs the next step: recording what service threads actually *do* while working for an app.

**Design findings:**
1. One-way graphics traffic (code `0x3` to the compositor, ~60/s per app) is very high-volume; features must handle it separately.
2. Shared UIDs (e.g. 10129 = GMS + GSF) cannot be separated by UID alone → goes in threats to validity.

---

## 4. Folder contents

```
ebpf-android-detect/
├── README.md                    ← this file
├── run1_binder_links.txt        ← Run 1 test data (4,093 links)
├── bpf/
│   ├── vmlinux.btf              ← kernel type info pulled from the phone
│   └── vmlinux.h                ← generated header used by eBPF programs
├── src/
│   ├── binder_trace.bpf.c       ← eBPF program (runs in the kernel)
│   └── binder_trace.c           ← loader (runs on the phone, prints results)
├── build/
│   ├── libbpf.a, bpf/           ← static libbpf 1.8 + headers
│   ├── binder_trace.bpf.o       ← compiled eBPF program
│   ├── binder_trace.skel.h      ← generated skeleton
│   └── binder_trace             ← final static x86-64 program (pushed to phone)
└── docs/
    └── lab-notebook.md          ← experiment log
```

---

## 5. How the prototype works

1. `binder_transaction` tracepoint fires **in the sending app**. If sender UID ≥ 10000 (an app), store `{uid, pid, tid, method code, comm}` in a BPF map keyed by the transaction ID (`debug_id`).
2. `binder_transaction_received` fires **in the receiving service thread** with the same `debug_id`. Look up the sender, emit an event `app → service thread` to a ring buffer, delete the map entry.
3. The loader prints each event:

```
APP uid=10168 SysUiBg pid=1203 -> SERVICE uid=1001 binder:1478_8 pid=1478 tid=2438 code=0xad
```
= System UI asked the radio service (method `0xad`); thread 2438 now works **on behalf of UID 10168**.

---

## 6. How to reproduce on your own PC (Windows)

### 6.1 Virtual phone
1. Android Studio → Device Manager. If the built-in download fails with *"Not in GZIP format"*, download the image in a browser:
   `https://dl.google.com/android/repository/sys-img/google_apis/x86_64-34_r14.zip`
   and extract it to `%LOCALAPPDATA%\Android\Sdk\system-images\android-34\google_apis\` (so `...\google_apis\x86_64\system.img` exists).
2. Create the phone with the PowerShell script in `docs/lab-notebook.md` (or ask Mahabubul), or via Device Manager with **API 34 + Google APIs** (NOT Google Play).
3. Start it:
   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd research-phone
   ```
4. In a second PowerShell tab:
   ```powershell
   Set-Alias adb "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   adb root
   ```

### 6.2 Build tools (WSL2 Ubuntu)
```bash
sudo apt update && sudo apt install -y build-essential clang llvm libelf-dev zlib1g-dev libcap-dev pkg-config git make libbpf-dev libssl-dev
cd ~ && git clone --recurse-submodules https://github.com/libbpf/bpftool.git
cd bpftool/src && make -j$(nproc) && sudo make install
```

### 6.3 Build the prototype (in Ubuntu, inside this folder)
```bash
make -C ~/bpftool/libbpf/src BUILD_STATIC_ONLY=1 OBJDIR=$(pwd)/build/libbpf DESTDIR=$(pwd)/build INCLUDEDIR= LIBDIR= UAPIDIR= install
clang -g -O2 -target bpf -D__TARGET_ARCH_x86 -I bpf -I build -c src/binder_trace.bpf.c -o build/binder_trace.bpf.o
bpftool gen skeleton build/binder_trace.bpf.o > build/binder_trace.skel.h
gcc -O2 -static -I build src/binder_trace.c build/libbpf.a -lelf -lzstd -lz -o build/binder_trace
```
(The `build/` folder already contains a working binary, so this is only needed after code changes.)

### 6.4 Run on the phone (PowerShell)
```powershell
adb push <path-to-folder>\build\binder_trace /data/local/tmp/
adb shell chmod 755 /data/local/tmp/binder_trace
adb shell /data/local/tmp/binder_trace          # Ctrl+C to stop
```
Record 30 s to a file:
```powershell
adb shell "timeout 30 /data/local/tmp/binder_trace" | Out-File -Encoding utf8 run_N.txt
```

### 6.5 Known problems and fixes
| Problem | Fix |
|---|---|
| `adb` not recognized | Run the `Set-Alias adb ...` line in every new PowerShell tab |
| Root lost after restarting the phone | Run `adb root` again |
| Emulator closed by accident | Start it again with the command in 6.1; nothing on the phone is lost |
| Forgot Ubuntu password | Windows PowerShell: `wsl -u root`, then `passwd <username>` |
| bpftool build fails on `openssl/opensslv.h` | `sudo apt install -y libssl-dev`, then rebuild |
| Pasted file text looks scrambled in terminal | Display glitch only; check with `wc -l <file>` |

---

## 7. Decisions made

- **Emulator** for development and most data collection; **one real rooted phone** added later (Phase 5) for overhead/battery tests and to re-run a malware subset (needed for a Q1-level paper).
- **Normal apps:** install from the Play Store on a second (Google Play) emulator, copy the APKs, install on the rooted research phone. No permission needed.
- **Malware:** MalwareBazaar (free, no approval). AndroZoo request as a free backup.
- **Safety:** malware stays zipped until inside the isolated virtual phone; never opened on Windows or a real phone.

---

## 8. Next steps

1. **Task 4 (core of RQ1):** tag what service threads *do* (file, network, process actions) with the requesting app's UID → first real measurement of the attribution gap.
2. Canary test app: performs known actions directly and through system services, to validate the collector.
3. Create a free MalwareBazaar account; send the AndroZoo request (with Dr. Hossain).
4. Suggested split from the plan: **[SYS]** collector, daemon, app · **[ML]** collection scripts, app list, features, models. Agree who takes which.
