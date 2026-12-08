#!/bin/bash
set -e
cd "$(dirname "$0")"

pandoc user-guide.md \
  --from=markdown \
  --to=html5 \
  --standalone \
  --embed-resources \
  --toc \
  --toc-depth=2 \
  --css=style.css \
  --metadata title="RARS-VECT User Guide" \
  -o user-guide.html

if command -v weasyprint >/dev/null 2>&1; then
  weasyprint user-guide.html user-guide.pdf
elif command -v chromium >/dev/null 2>&1; then
  chromium --headless --disable-gpu --no-pdf-header-footer \
    --print-to-pdf=user-guide.pdf \
    "file://$(pwd)/user-guide.html" 2>/dev/null
else
  pandoc user-guide.md \
    --from=markdown \
    --pdf-engine=xelatex \
    -V geometry:margin=20mm \
    -V fontsize=11pt \
    --toc \
    -o user-guide.pdf
fi
