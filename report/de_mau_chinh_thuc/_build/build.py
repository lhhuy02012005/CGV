# -*- coding: utf-8 -*-
"""Sinh đề thực hành từ lời giải gốc.

Cấu trúc nguồn: _build/de_NN/ gồm
  - <Class>.java  : lời giải đầy đủ; dòng `// @STUB <câu lệnh>` đặt ngay trên chữ ký hàm TODO
  - de.md         : nội dung tờ đề với placeholder {{A_CODE}}, {{A_OUT}}, {{B_CODE}}, {{B_OUT}}
  - goi_y.md      : gợi ý chấm và vấn đáp (chép nguyên)
  - order.txt     : 2 dòng: tên class Phần A, tên class Phần B

Kết quả: de_so_NN/{de,dap_an}/*.java, DE_SO_NN.md, GOI_Y_VAN_DAP.md.
Chạy: python build.py 11 12 ...
"""
import os, re, shutil, subprocess, sys, tempfile

ROOT = os.path.dirname(os.path.abspath(__file__))
OUT_ROOT = os.path.dirname(ROOT)

HEADER = """| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: {ENV} Chạy `javac -encoding UTF-8 {A}.java && java {A}` · CẤM dùng AI |"""

FOOTER = """> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
"""


MARK = re.compile(r'^[ \t]*// @STUB ?(.*)\n', re.M)


def stub_methods(src):
    """Thay thân của hàm đứng ngay sau `// @STUB x` bằng `{ x }` và bỏ dòng đánh dấu."""
    while True:
        m = MARK.search(src)
        if not m:
            return src
        stub = m.group(1).strip()
        start = m.end()                       # đầu chữ ký hàm
        brace = src.index('{', start)         # '{' mở thân hàm
        depth, k = 0, brace
        while True:
            ch = src[k]
            if ch in '"\'':                       # bỏ qua chuỗi / ký tự (có xử lý escape)
                k += 1
                while src[k] != ch:
                    k += 2 if src[k] == '\\' else 1
            elif src.startswith('//', k):        # bỏ qua comment dòng
                k = src.index('\n', k)
            elif ch == '{': depth += 1
            elif ch == '}':
                depth -= 1
                if depth == 0: break
            k += 1
        sig = src[start:brace].rstrip()
        body = (' ' + stub + ' ') if stub else ' '
        src = src[:m.start()] + sig + ' {' + body + '}' + src[k + 1:]


def strip_markers(src):
    return '\n'.join(l for l in src.split('\n') if not re.match(r'^\s*// @STUB', l))


def run(cmd, cwd=None, timeout=120):
    r = subprocess.run(cmd, cwd=cwd, capture_output=True, timeout=timeout)
    out = r.stdout.decode('utf-8', 'replace').replace('\r\n', '\n')
    err = r.stderr.decode('utf-8', 'replace')
    if r.returncode != 0:
        raise SystemExit(f"FAILED {' '.join(cmd)}\n{out}\n{err}")
    return out


def build(nn):
    src_dir = os.path.join(ROOT, f'de_{nn}')
    a_cls, b_cls = open(os.path.join(src_dir, 'order.txt'), encoding='utf-8').read().split()
    out_dir = os.path.join(OUT_ROOT, f'de_so_{nn}')
    for sub in ('de', 'dap_an'):
        os.makedirs(os.path.join(out_dir, sub), exist_ok=True)
    codes, outs = {}, {}
    for cls in (a_cls, b_cls):
        raw = open(os.path.join(src_dir, cls + '.java'), encoding='utf-8').read()
        sol, skel = strip_markers(raw), stub_methods(raw)
        open(os.path.join(out_dir, 'dap_an', cls + '.java'), 'w', encoding='utf-8', newline='\n').write(sol)
        open(os.path.join(out_dir, 'de', cls + '.java'), 'w', encoding='utf-8', newline='\n').write(skel)
        codes[cls] = skel.rstrip()
        for kind in ('dap_an', 'de'):
            tmp = tempfile.mkdtemp()
            run(['javac', '-encoding', 'UTF-8', '-d', tmp, os.path.join(out_dir, kind, cls + '.java')])
            o = run(['java', '-Dstdout.encoding=UTF-8', '-cp', tmp, cls])
            shutil.rmtree(tmp, ignore_errors=True)
            if kind == 'dap_an':
                outs[cls] = o.rstrip()
            else:
                print(f'  [{nn}] khung {cls} chạy được, dòng đầu: {o.splitlines()[0] if o else "(trống)"}')
    tpl = open(os.path.join(src_dir, 'de.md'), encoding='utf-8').read()
    env = re.search(r'<!--ENV:(.*?)-->', tpl, re.S).group(1).strip()
    tpl = re.sub(r'<!--ENV:.*?-->\n?', '', tpl, flags=re.S)
    doc = (tpl.replace('{{HEADER}}', HEADER.replace('{ENV}', env).replace('{A}', a_cls))
              .replace('{{A_CODE}}', codes[a_cls]).replace('{{B_CODE}}', codes[b_cls])
              .replace('{{A_OUT}}', outs[a_cls]).replace('{{B_OUT}}', outs[b_cls])
              .replace('{{FOOTER}}', FOOTER))
    open(os.path.join(out_dir, f'DE_SO_{nn}.md'), 'w', encoding='utf-8', newline='\n').write(doc)
    shutil.copy(os.path.join(src_dir, 'goi_y.md'), os.path.join(out_dir, 'GOI_Y_VAN_DAP.md'))
    print(f'== Đề {nn}: OK ({a_cls}: {len(outs[a_cls].splitlines())} dòng, {b_cls}: {len(outs[b_cls].splitlines())} dòng)')
    print(outs[a_cls]); print('--'); print(outs[b_cls])


if __name__ == '__main__':
    for nn in sys.argv[1:]:
        build(nn)
