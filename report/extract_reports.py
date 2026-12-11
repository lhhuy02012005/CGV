from pathlib import Path
from docx import Document
import pdfplumber

files = [
 Path(r"C:\Users\Nguyen van khanh\Downloads\Nhóm-06_Tìm-hiểu-Spring-Boot-và-ứng-dụng-xây-dựng-Backend-cho-hệ-thống-đặt-vé-xem-phim-CineMatrix.docx"),
 Path(r"C:\Users\Nguyen van khanh\Downloads\BCCN-VuHongVinhKhang.docx"),
 Path(r"C:\Users\Nguyen van khanh\Downloads\BCCN-NguyenVanKhanh (1).docx"),
 Path(r"C:\Users\Nguyen van khanh\Downloads\BCCN-LeHuuHuy.docx"),
]
out = Path(r"E:\CGV\report\extracted")
out.mkdir(parents=True, exist_ok=True)

for path in files:
    doc=Document(path)
    lines=[]
    lines.append(f"FILE: {path.name}")
    lines.append(f"PARAGRAPHS: {len(doc.paragraphs)} TABLES: {len(doc.tables)}")
    for i,p in enumerate(doc.paragraphs,1):
        text=' '.join(p.text.split())
        if text:
            style=p.style.name if p.style else ''
            lines.append(f"P{i} [{style}] {text}")
    for ti,t in enumerate(doc.tables,1):
        lines.append(f"TABLE {ti} rows={len(t.rows)} cols={len(t.columns)}")
        for ri,row in enumerate(t.rows,1):
            vals=[' '.join(c.text.split()) for c in row.cells]
            lines.append(f"T{ti}R{ri}: " + ' | '.join(vals))
    txt='\n'.join(lines)
    (out/(path.stem+'.txt')).write_text(txt, encoding='utf-8')
    print(path.name, '->', len(doc.paragraphs), 'paragraphs', len(doc.tables), 'tables', 'chars', len(txt))

pdf=Path(r"C:\Users\Nguyen van khanh\Downloads\Nhóm-06_Tìm-hiểu-Spring-Boot-và-ứng-dụng-xây-dựng-Backend-cho-hệ-thống-đặt-vé-xem-phim-CineMatrix.pdf")
with pdfplumber.open(pdf) as p:
    pages=[]
    for i,page in enumerate(p.pages,1):
        text=page.extract_text() or ''
        pages.append(f"\n=== PAGE {i} ===\n{text}")
    ptxt='\n'.join(pages)
(out/(pdf.stem+'.txt')).write_text(ptxt, encoding='utf-8')
print(pdf.name, '->', len(pages), 'pages', 'chars', len(ptxt))
