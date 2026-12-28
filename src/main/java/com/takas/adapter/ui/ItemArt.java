package com.takas.adapter.ui;

import com.takas.domain.model.Item;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Eşya simgeleri: resim dosyası kullanmadan, kodla çizilir (64 birimlik kare üzerinde). */
final class ItemArt {
    private ItemArt() { }

    /** Nadirlik renginde zemin üzerine eşyanın simgesini çizer. */
    static void paint(Graphics2D g, Item item, Color rarity, int x, int y, int size) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        g2.scale(size / 64.0, size / 64.0);
        g2.setPaint(new GradientPaint(0, 0, rarity.brighter(), 64, 64, rarity.darker()));
        g2.fillRoundRect(0, 0, 64, 64, 18, 18);
        g2.setColor(new Color(255, 255, 255, 34));
        Area gloss = new Area(new Ellipse2D.Double(-10, -26, 84, 56));
        gloss.intersect(new Area(new RoundRectangle2D.Double(0, 0, 64, 64, 18, 18)));
        g2.fill(gloss);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (item.name()) {
            case "Kılıç" -> sword(g2);
            case "Kalkan" -> shield(g2, rarity);
            case "Asa" -> staff(g2);
            case "Yay" -> bow(g2);
            default -> g2.drawRoundRect(18, 18, 28, 28, 6, 6);
        }
        g2.dispose();
    }

    private static void sword(Graphics2D g) {
        AffineTransform old = g.getTransform();
        g.rotate(Math.toRadians(45), 32, 32);
        Path2D blade = new Path2D.Double();
        blade.moveTo(32, 4);
        blade.lineTo(37, 12);
        blade.lineTo(37, 40);
        blade.lineTo(27, 40);
        blade.lineTo(27, 12);
        blade.closePath();
        g.fill(blade);
        g.fillRoundRect(20, 41, 24, 5, 4, 4);
        g.fillRoundRect(29, 46, 6, 11, 4, 4);
        g.setTransform(old);
    }

    private static void shield(Graphics2D g, Color rarity) {
        Path2D p = new Path2D.Double();
        p.moveTo(32, 11);
        p.curveTo(39, 16, 45, 17, 50, 17);
        p.curveTo(50, 36, 45, 47, 32, 54);
        p.curveTo(19, 47, 14, 36, 14, 17);
        p.curveTo(19, 17, 25, 16, 32, 11);
        g.fill(p);
        g.setColor(rarity.darker());
        g.drawLine(32, 20, 32, 45);
        g.drawLine(22, 29, 42, 29);
    }

    private static void staff(Graphics2D g) {
        g.drawLine(20, 52, 38, 26);
        g.fillOval(35, 11, 17, 17);
        g.drawLine(22, 14, 22, 22);
        g.drawLine(18, 18, 26, 18);
        g.drawLine(50, 37, 50, 43);
        g.drawLine(47, 40, 53, 40);
    }

    private static void bow(Graphics2D g) {
        Path2D arc = new Path2D.Double();
        arc.moveTo(20, 12);
        arc.curveTo(50, 14, 52, 38, 52, 46);
        g.draw(arc);
        g.setStroke(new BasicStroke(1.8f));
        g.drawLine(20, 12, 52, 46);
        g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(17, 48, 47, 18);
        g.drawLine(47, 18, 39, 19);
        g.drawLine(47, 18, 46, 26);
    }
}
