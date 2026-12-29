package br.com.alertas.funcoes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class MiniaturaTest {

    @Test
    void reduzMantendoAProporcao() throws IOException {
        BufferedImage m = abrir(Miniatura.gerar(imagem(4000, 3000, "jpg", BufferedImage.TYPE_INT_RGB)));
        assertEquals(320, m.getWidth());
        assertEquals(240, m.getHeight());
    }

    @Test
    void naoAumentaImagemPequena() throws IOException {
        assertEquals(100, abrir(Miniatura.gerar(imagem(100, 50, "png", BufferedImage.TYPE_INT_RGB))).getWidth());
    }

    @Test
    void transparenciaViraBranco() throws IOException {
        BufferedImage m = abrir(Miniatura.gerar(imagem(50, 50, "png", BufferedImage.TYPE_INT_ARGB)));
        assertEquals(0xFFFFFFFF, m.getRGB(25, 25));
    }

    @Test
    void recusaArquivoQueNaoEImagem() {
        assertThrows(IOException.class, () -> Miniatura.gerar("nao sou imagem".getBytes()));
    }

    @Test
    void recusaGravarNoBucketDeOrigem() {
        assertThrows(IllegalStateException.class, () -> MiniaturaHandler.exigirBucketsDiferentes("a", "a"));
    }

    private static byte[] imagem(int largura, int altura, String formato, int tipo) throws IOException {
        var saida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(largura, altura, tipo), formato, saida);
        return saida.toByteArray();
    }

    private static BufferedImage abrir(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }
}
