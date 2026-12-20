package com.kayconnect.invoicing.application;

import com.kayconnect.invoicing.domain.Invoice;
import com.kayconnect.invoicing.domain.InvoiceLine;
import com.kayconnect.invoicing.domain.InvoiceParty;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

/**
 * Mise en page A4 d'une facture (texte uniquement, police Helvetica standard). Les caractères que
 * la police ne sait pas encoder sont remplacés par « ? » plutôt que de faire échouer le rendu.
 */
@Component
class InvoicePdfRenderer {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC);
    private static final float MARGIN = 50;
    private static final float LINE = 14;
    private static final int DESCRIPTION_WIDTH = 60;

    private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    /**
     * @param creditedNumber numéro de la facture créditée (avoir), sinon {@code null}
     */
    byte[] render(Invoice invoice, String creditedNumber) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                Writer writer = new Writer(content, page.getMediaBox().getHeight() - MARGIN);
                writer.text(bold, 18, MARGIN, (invoice.isCreditNote() ? "AVOIR " : "FACTURE ") + invoice.getNumber());
                writer.text(regular, 10, MARGIN, "Date d'émission : " + DATE.format(invoice.getIssuedAt()));
                if (invoice.isCreditNote()) {
                    writer.text(regular, 10, MARGIN, "Avoir sur la facture " + creditedNumber);
                }
                writer.skip();

                float top = writer.y;
                writer.party("Vendeur", invoice.getSeller(), MARGIN);
                float sellerBottom = writer.y;
                writer.y = top;
                writer.party("Client", invoice.getCustomer(), 320);
                writer.y = Math.min(sellerBottom, writer.y);
                writer.skip();

                writer.cell(bold, 10, 360, "Qté");
                writer.cell(bold, 10, 400, "Prix unitaire");
                writer.cell(bold, 10, 480, "Montant");
                writer.text(bold, 10, MARGIN, "Désignation");
                for (InvoiceLine line : invoice.getLines()) {
                    writer.cell(regular, 10, 360, String.valueOf(line.getQuantity()));
                    writer.cell(regular, 10, 400, amount(line.getUnitAmount()));
                    writer.cell(regular, 10, 480, amount(line.getAmount()));
                    for (String part : wrap(line.getDescription())) {
                        writer.text(regular, 10, MARGIN, part);
                    }
                }
                writer.skip();

                String rate = String.format(Locale.ROOT, "%.2f", invoice.getTaxRateBasisPoints() / 100.0)
                        .replaceAll("\\.?0+$", "");
                writer.text(regular, 10, 360, "Total hors taxes : " + amount(invoice.getNetAmount()) + " " + invoice.getCurrency());
                writer.text(regular, 10, 360, invoice.getTaxLabel() + " (" + rate + " %) : "
                        + amount(invoice.getTaxAmount()) + " " + invoice.getCurrency());
                writer.text(bold, 11, 360, "Total TTC : " + amount(invoice.getTotalAmount()) + " " + invoice.getCurrency());
                writer.skip();
                writer.text(regular, 9, MARGIN, (invoice.isCreditNote() ? "Montant remboursé." : "Facture acquittée.")
                        + " KayConnect — Le contact devient connexion.");
            }
            document.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private final class Writer {

        private final PDPageContentStream content;
        private float y;

        Writer(PDPageContentStream content, float y) {
            this.content = content;
            this.y = y;
        }

        /** Écrit puis passe à la ligne suivante. */
        void text(PDType1Font font, float size, float x, String value) throws IOException {
            cell(font, size, x, value);
            y -= LINE;
        }

        /** Écrit sur la ligne courante, sans avancer (colonnes d'un tableau). */
        void cell(PDType1Font font, float size, float x, String value) throws IOException {
            content.beginText();
            content.setFont(font, size);
            content.newLineAtOffset(x, y);
            content.showText(encodable(font, value));
            content.endText();
        }

        void party(String title, InvoiceParty party, float x) throws IOException {
            text(bold, 10, x, title);
            text(regular, 10, x, party.name());
            if (party.address() != null) {
                text(regular, 10, x, party.address());
            }
            if (party.taxId() != null) {
                text(regular, 10, x, "NINEA : " + party.taxId());
            }
            if (party.registrationNumber() != null) {
                text(regular, 10, x, "RCCM : " + party.registrationNumber());
            }
            if (party.email() != null) {
                text(regular, 10, x, party.email());
            }
        }

        void skip() {
            y -= LINE;
        }
    }

    private static String amount(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    private static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (current.length() > 0 && current.length() + word.length() + 1 > DESCRIPTION_WIDTH) {
                lines.add(current.toString());
                current.setLength(0);
            }
            if (current.length() > 0) {
                current.append(' ');
            }
            current.append(word);
        }
        lines.add(current.toString());
        return lines;
    }

    private static String encodable(PDType1Font font, String value) {
        StringBuilder result = new StringBuilder(value.length());
        value.codePoints().forEach(codePoint -> {
            String character = new String(Character.toChars(codePoint));
            try {
                font.encode(character);
                result.append(character);
            } catch (IOException | IllegalArgumentException ex) {
                result.append(Character.isSpaceChar(codePoint) ? " " : "?");
            }
        });
        return result.toString();
    }
}
