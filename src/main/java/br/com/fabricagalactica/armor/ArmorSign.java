package br.com.fabricagalactica.armor;

import net.minecraft.network.chat.Component;

/** A constelação gravada em cada peça da armadura e em cada ferramenta. As estrelas ficam em uma tela de 200 por 100, e as linhas ligam elas de duas em duas. */
public enum ArmorSign {
    ORION("orion", 0x6FC8FF, new int[] {58, 16, 82, 38, 144, 24, 122, 54, 92, 58, 62, 84, 152, 82},
            new int[] {0, 1, 1, 2, 2, 3, 3, 4, 4, 1, 4, 5, 3, 6}, 0, 2, 5, 6),
    PEGASUS("pegasus", 0x6FF2E0, new int[] {28, 20, 62, 36, 98, 46, 122, 26, 154, 18, 132, 60, 168, 78, 90, 72, 48, 82, 176, 44},
            new int[] {0, 1, 1, 2, 2, 3, 3, 4, 2, 5, 5, 6, 2, 7, 7, 8, 7, 5, 5, 9}, 0, 4, 6, 8),
    CASSIOPEIA("cassiopeia", 0xFF8BEA, new int[] {30, 30, 66, 74, 100, 42, 136, 78, 172, 26},
            new int[] {0, 1, 1, 2, 2, 3, 3, 4}, 0, 2, 4),
    /** O Cinzel, de quem lavra a pedra. */
    CHISEL("chisel", 0xFFB04A, new int[] {26, 66, 58, 34, 100, 18, 142, 34, 174, 66, 100, 52, 100, 86},
            new int[] {0, 1, 1, 2, 2, 3, 3, 4, 2, 5, 5, 6}, 0, 2, 4, 6),
    PERSEUS("perseus", 0xFF5D7C, new int[] {104, 14, 96, 42, 66, 50, 34, 74, 132, 46, 168, 28, 112, 66, 142, 86},
            new int[] {0, 1, 1, 2, 2, 3, 1, 4, 4, 5, 1, 6, 6, 7}, 0, 3, 5, 7),
    ARCHER("archer", 0xB48CFF, new int[] {28, 50, 60, 24, 62, 72, 100, 46, 132, 18, 140, 72, 172, 48, 100, 88},
            new int[] {0, 1, 0, 2, 1, 3, 2, 3, 3, 4, 3, 5, 4, 6, 5, 6, 2, 7, 7, 5}, 0, 3, 6, 7),
    HARE("hare", 0xFFD566, new int[] {52, 14, 76, 18, 70, 46, 104, 40, 140, 54, 168, 78, 122, 80, 78, 78},
            new int[] {0, 2, 1, 2, 2, 3, 3, 4, 4, 5, 4, 6, 6, 7, 7, 2}, 2, 4, 7);

    private final String id;
    private final int color;
    private final int[] stars;
    private final int[] lines;
    /** As estrelas onde cabe um módulo. */
    private final int[] sockets;

    ArmorSign(String id, int color, int[] stars, int[] lines, int... sockets) {
        this.id = id;
        this.color = color;
        this.stars = stars;
        this.lines = lines;
        this.sockets = sockets;
    }

    public int color() {
        return color;
    }

    public int stars() {
        return stars.length / 2;
    }

    public int x(int star) {
        return stars[star * 2];
    }

    public int y(int star) {
        return stars[star * 2 + 1];
    }

    public int lines() {
        return lines.length / 2;
    }

    public int from(int line) {
        return lines[line * 2];
    }

    public int to(int line) {
        return lines[line * 2 + 1];
    }

    public int sockets() {
        return sockets.length;
    }

    /** A estrela deste encaixe. */
    public int star(int socket) {
        return sockets[socket];
    }

    public Component title() {
        return Component.translatable("armor_sign.fabrica_galactica." + id);
    }
}
