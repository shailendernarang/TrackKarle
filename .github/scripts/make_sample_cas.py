"""Makes a password-protected sample CAS PDF (made-up holdings) for the emulator demo.
Layout follows a CAMS detailed statement closely enough for the parser."""
import sys
from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas
from pypdf import PdfReader, PdfWriter

out, password = sys.argv[1], sys.argv[2]
lines = [
    "Consolidated Account Statement",
    "01-Apr-2025 To 19-Dec-2026",
    "Folio No: 1234567890 / 12 PAN: ABCDE1234F KYC: OK PAN: OK",
    "Sample Investor",
    "PP01-Parag Parikh Flexi Cap Fund - Direct Plan Growth (Non-Demat) - ISIN: INF879O01027 Registrar : KFINTECH",
    "Opening Unit Balance: 0.000",
    "Closing Unit Balance: 1,234.567 NAV on 19-Dec-2026: INR 85.43 Total Cost Value: 80,000.00 Market Value on 19-Dec-2026: INR 1,05,469.06",
    "HDFC1-HDFC Index Fund - Nifty 50 Plan - Direct Plan - ISIN: INF179K01WA6 Registrar : CAMS",
    "Closing Unit Balance: 150.250 NAV on 19-Dec-2026: INR 230.40 Total Cost Value: 30,000.00 Market Value on 19-Dec-2026: INR 34,617.60",
    "Folio No: 9988776655 PAN: ABCDE1234F KYC: OK",
    "Q12-Quant Small Cap Fund - Growth - Direct Plan - ISIN: INF966L01689 Registrar : KFINTECH",
    "Closing Unit Balance: 210.000 NAV on 19-Dec-2026: INR 250.00 Total Cost Value: 48,000.00 Market Value on 19-Dec-2026: INR 52,500.00",
    "Folio No: 4455667788 PAN: ABCDE1234F KYC: OK",
    "B92Z-Aditya Birla Sun Life Liquid Fund - Growth-Direct Plan - ISIN: INF209K01VA3 Registrar : CAMS",
    "Closing Unit Balance: 12.345 NAV on 19-Dec-2026: INR 420.12 Total Cost Value: 5,000.00 Market Value on 19-Dec-2026: INR 5,186.42",
]
plain = out + ".plain.pdf"
c = canvas.Canvas(plain, pagesize=A4)
c.setFont("Helvetica", 6.5)
y = 800
for line in lines:
    c.drawString(30, y, line)
    y -= 14
c.save()

w = PdfWriter(clone_from=PdfReader(plain))
w.encrypt(user_password=password, owner_password=password + "-owner", algorithm="AES-128")
with open(out, "wb") as f:
    w.write(f)
print("wrote", out)
