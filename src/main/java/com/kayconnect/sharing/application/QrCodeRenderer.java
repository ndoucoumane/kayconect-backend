package com.kayconnect.sharing.application;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.sharing.domain.QrColors;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Component;

/**
 * Génère les QR Codes (ZXing) en PNG et en SVG vectoriel. La marge (« quiet zone ») est exprimée en
 * modules et ajoutée par le rendu ; les modules ne sont jamais déformés (taille entière en pixels).
 */
@Component
public class QrCodeRenderer {

    public static final int MIN_PNG_SIZE = 256;
    public static final int MAX_PNG_SIZE = 2048;

    /** Matrice brute : un élément par module, sans marge. */
    public BitMatrix matrix(String content, QrRenderOptions options) {
        try {
            return new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.valueOf(options.errorCorrection().name()),
                    EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name(),
                    EncodeHintType.MARGIN, 0));
        } catch (WriterException ex) {
            throw new IllegalStateException("QR code generation failed", ex);
        }
    }

    public byte[] png(String content, QrRenderOptions options, int size) {
        if (size < MIN_PNG_SIZE || size > MAX_PNG_SIZE) {
            throw new BusinessRuleException("QR_SIZE_OUT_OF_RANGE",
                    "La taille doit être comprise entre " + MIN_PNG_SIZE + " et " + MAX_PNG_SIZE + " pixels.");
        }
        BitMatrix matrix = matrix(content, options);
        int modules = matrix.getWidth() + 2 * options.margin();
        int modulePixels = size / modules;
        int offset = (size - modulePixels * modules) / 2 + options.margin() * modulePixels;

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(QrColors.toRgb(options.backgroundColor())));
            graphics.fillRect(0, 0, size, size);
            graphics.setColor(new Color(QrColors.toRgb(options.foregroundColor())));
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    if (matrix.get(x, y)) {
                        graphics.fillRect(offset + x * modulePixels, offset + y * modulePixels, modulePixels, modulePixels);
                    }
                }
            }
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", output);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return output.toByteArray();
    }

    /** SVG vectoriel (impression à toute taille) : un chemin unique pour les modules foncés. */
    public String svg(String content, QrRenderOptions options) {
        BitMatrix matrix = matrix(content, options);
        int margin = options.margin();
        int dimension = matrix.getWidth() + 2 * margin;
        StringBuilder path = new StringBuilder();
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                if (matrix.get(x, y)) {
                    path.append('M').append(x + margin).append(' ').append(y + margin).append("h1v1h-1z");
                }
            }
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + dimension + " " + dimension
                + "\" width=\"" + dimension * 10 + "\" height=\"" + dimension * 10 + "\" shape-rendering=\"crispEdges\">"
                + "<rect width=\"100%\" height=\"100%\" fill=\"" + options.backgroundColor() + "\"/>"
                + "<path fill=\"" + options.foregroundColor() + "\" d=\"" + path + "\"/>"
                + "</svg>\n";
    }
}
