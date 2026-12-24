package vn.qlda.view.component;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;

/** Biểu tượng nét mảnh cho thanh điều hướng, vẽ bằng mã nên không cần tệp ảnh và nét ở mọi độ phân giải. */
public enum NavIcon implements Icon {
    DASHBOARD {
        @Override
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(2, 2, 6, 8, 2, 2));
            g.draw(new RoundRectangle2D.Double(11, 2, 6, 5, 2, 2));
            g.draw(new RoundRectangle2D.Double(2, 13, 6, 4, 2, 2));
            g.draw(new RoundRectangle2D.Double(11, 10, 6, 7, 2, 2));
        }
    },
    PROJECT {
        @Override
        void draw(Graphics2D g) {
            line(g, 2, 5, 2, 16, 17, 16, 17, 5, 9, 5, 7, 3, 2, 3, 2, 5);
        }
    },
    TASK {
        @Override
        void draw(Graphics2D g) {
            line(g, 2, 5, 4, 7, 7, 3);
            line(g, 10, 5, 17, 5);
            line(g, 2, 13, 4, 15, 7, 11);
            line(g, 10, 13, 17, 13);
        }
    },
    PLAN {
        @Override
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(2, 3, 8, 3, 2, 2));
            g.draw(new RoundRectangle2D.Double(6, 8, 8, 3, 2, 2));
            g.draw(new RoundRectangle2D.Double(10, 13, 7, 3, 2, 2));
        }
    },
    REPORT {
        @Override
        void draw(Graphics2D g) {
            line(g, 2, 2, 2, 17, 17, 17);
            line(g, 6, 14, 6, 10);
            line(g, 10, 14, 10, 5);
            line(g, 14, 14, 14, 8);
        }
    },
    CHAT {
        @Override
        void draw(Graphics2D g) {
            line(g, 2, 3, 17, 3, 17, 13, 9, 13, 5, 17, 5, 13, 2, 13, 2, 3);
        }
    },
    USERS {
        @Override
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(4, 2, 6, 6));
            Path2D body = new Path2D.Double();
            body.moveTo(1, 16);
            body.curveTo(1, 9, 13, 9, 13, 16);
            g.draw(body);
            line(g, 13, 3, 15, 5, 13, 8);
            line(g, 15, 11, 18, 16);
        }
    },
    SYSTEM {
        @Override
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 2, 13, 4));
            line(g, 3, 4, 3, 15);
            line(g, 16, 4, 16, 15);
            Path2D rings = new Path2D.Double();
            rings.moveTo(3, 9);
            rings.curveTo(3, 12, 16, 12, 16, 9);
            rings.moveTo(3, 15);
            rings.curveTo(3, 18, 16, 18, 16, 15);
            g.draw(rings);
        }
    };

    private static final int SIZE = 19;

    abstract void draw(Graphics2D g);

    static void line(Graphics2D g, double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        g.draw(path);
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = Painting.smooth(graphics);
        try {
            g.translate(x, y);
            g.setColor(component.getForeground());
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            draw(g);
        } finally {
            g.dispose();
        }
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
