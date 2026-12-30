package br.com.alertas.funcoes;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;

/** Reduz uma imagem para caber em um quadrado de {@value #LADO} pixels, sempre em JPEG. */
final class Miniatura {

    static final int LADO = 320;

    static {
        ImageIO.setUseCache(false); // não precisa de arquivo temporário
    }

    private Miniatura() {
    }

    static byte[] gerar(byte[] original) throws IOException {
        try (var entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(original))) {
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) {
                throw new IOException("O arquivo não é uma imagem conhecida");
            }
            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada, true, true);
                return jpeg(reduzir(ler(leitor)));
            } finally {
                leitor.dispose();
            }
        }
    }

    /** Lê 1 a cada N pixels: um arquivo pequeno pode abrir em bilhões de pixels e estourar a memória. */
    private static BufferedImage ler(ImageReader leitor) throws IOException {
        int maior = Math.max(leitor.getWidth(0), leitor.getHeight(0));
        int passo = Math.max(1, maior / (LADO * 2));
        var parametros = leitor.getDefaultReadParam();
        parametros.setSourceSubsampling(passo, passo, 0, 0);
        return leitor.read(0, parametros);
    }

    private static BufferedImage reduzir(BufferedImage imagem) {
        double escala = Math.min(1, (double) LADO / Math.max(imagem.getWidth(), imagem.getHeight()));
        int largura = Math.max(1, (int) Math.round(imagem.getWidth() * escala));
        int altura = Math.max(1, (int) Math.round(imagem.getHeight() * escala));
        var saida = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = saida.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // JPEG não tem transparência: sem o fundo branco, ela viraria preto.
        g.drawImage(imagem, 0, 0, largura, altura, Color.WHITE, null);
        g.dispose();
        return saida;
    }

    private static byte[] jpeg(BufferedImage imagem) throws IOException {
        var saida = new ByteArrayOutputStream();
        ImageIO.write(imagem, "jpg", saida);
        return saida.toByteArray();
    }
}
