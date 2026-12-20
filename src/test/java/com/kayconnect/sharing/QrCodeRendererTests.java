package com.kayconnect.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.kayconnect.sharing.application.QrCodeRenderer;
import com.kayconnect.sharing.application.QrRenderOptions;
import com.kayconnect.sharing.domain.ErrorCorrection;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

class QrCodeRendererTests {

    private static final String URL = "https://kayconnect.com/p/bl3Ha5vWMjpZ?src=qr";
    private final QrCodeRenderer renderer = new QrCodeRenderer();

    @Test
    void pngDecodesBackToTheEncodedUrl() throws Exception {
        QrRenderOptions options = new QrRenderOptions(ErrorCorrection.H, 4, "#0A2540", "#FFFFFF");

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(renderer.png(URL, options, 512)));

        assertThat(image.getWidth()).isEqualTo(512);
        assertThat(image.getHeight()).isEqualTo(512);
        assertThat(image.getRGB(0, 0) & 0xFFFFFF).isEqualTo(0xFFFFFF);
        assertThat(decode(image)).isEqualTo(URL);
    }

    @Test
    void everyErrorCorrectionLevelProducesAReadableCode() throws Exception {
        for (ErrorCorrection level : ErrorCorrection.values()) {
            byte[] png = renderer.png(URL, new QrRenderOptions(level, 2, "#000000", "#FFFFFF"), 256);
            assertThat(decode(ImageIO.read(new ByteArrayInputStream(png)))).isEqualTo(URL);
        }
    }

    @Test
    void sizeIsBounded() {
        QrRenderOptions options = new QrRenderOptions(ErrorCorrection.M, 4, "#000000", "#FFFFFF");
        assertThatThrownBy(() -> renderer.png(URL, options, 255)).extracting("code").isEqualTo("QR_SIZE_OUT_OF_RANGE");
        assertThatThrownBy(() -> renderer.png(URL, options, 2049)).extracting("code").isEqualTo("QR_SIZE_OUT_OF_RANGE");
    }

    @Test
    void svgIsWellFormedAndDrawsEveryDarkModule() throws Exception {
        QrRenderOptions options = new QrRenderOptions(ErrorCorrection.Q, 4, "#0A2540", "#F5F7FA");
        BitMatrix matrix = renderer.matrix(URL, options);
        int darkModules = 0;
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                darkModules += matrix.get(x, y) ? 1 : 0;
            }
        }

        String svg = renderer.svg(URL, options);
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(svg)));

        int dimension = matrix.getWidth() + 8;
        assertThat(document.getDocumentElement().getAttribute("viewBox")).isEqualTo("0 0 " + dimension + " " + dimension);
        String path = document.getElementsByTagName("path").item(0).getAttributes().getNamedItem("d").getNodeValue();
        assertThat(path.split("z")).hasSize(darkModules);
        assertThat(svg).contains("fill=\"#0A2540\"").contains("fill=\"#F5F7FA\"").doesNotContain("<script");
    }

    static String decode(BufferedImage image) throws Exception {
        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        RGBLuminanceSource source = new RGBLuminanceSource(image.getWidth(), image.getHeight(), pixels);
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source)),
                Map.of(DecodeHintType.PURE_BARCODE, Boolean.FALSE)).getText();
    }
}
