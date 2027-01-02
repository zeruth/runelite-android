// host-contract: args=build/compat-tests/awt/facts/desktop-module-gaps.txt patched-args=shadow
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager2;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.beans.EventHandler;
import java.beans.beancontext.BeanContextServicesSupport;
import java.beans.beancontext.BeanContextSupport;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.Arrays;
import java.util.Iterator;
import javax.accessibility.AccessibleAction;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.plugins.tiff.BaselineTIFFTagSet;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.print.ServiceUI;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.filechooser.FileSystemView;

/** The java.desktop types and members that came last: TIFF, multi-resolution images, bean contexts, EventHandler, layout caching. */
public class TestDesktopModuleGapContracts {
    private static ContractFacts facts;

    public static void main(String[] args) throws Exception {
        facts = new ContractFacts(args);
        tiff();
        images();
        beans();
        layout();
        members();
        facts.finish("TestDesktopModuleGapContracts");
    }

    private static void tiff() throws Exception {
        facts.fact("TIFF readers", ImageIO.getImageReadersByFormatName("tiff").hasNext() + " " + ImageIO.getImageReadersBySuffix("tif").hasNext() + " " + ImageIO.getImageReadersByMIMEType("image/tiff").hasNext());
        for (int type : new int[] {BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_4BYTE_ABGR, BufferedImage.TYPE_BYTE_GRAY, BufferedImage.TYPE_BYTE_BINARY, BufferedImage.TYPE_BYTE_INDEXED}) {
            BufferedImage image = new BufferedImage(23, 17, type);
            for (int y = 0; y < 17; y++) for (int x = 0; x < 23; x++) image.setRGB(x, y, 0xFF000000 | x * 11 << 16 | y * 15 << 8 | (x ^ y) * 8);
            for (String compression : new String[] {null, "LZW", "PackBits", "Deflate"}) {
                javax.imageio.ImageWriter writer = ImageIO.getImageWritersByFormatName("tiff").next();
                javax.imageio.ImageWriteParam param = writer.getDefaultWriteParam();
                if (compression != null) {
                    param.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionType(compression);
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (javax.imageio.stream.ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
                    writer.setOutput(stream);
                    writer.write(null, new javax.imageio.IIOImage(image, null, null), param);
                }
                BufferedImage back = ImageIO.read(new ByteArrayInputStream(out.toByteArray()));
                boolean same = back.getWidth() == 23 && back.getHeight() == 17;
                for (int y = 0; same && y < 17; y++) for (int x = 0; x < 23; x++) same &= back.getRGB(x, y) == image.getRGB(x, y);
                facts.fact("TIFF " + type + " " + compression, same + " " + back.getType());
                if (type == BufferedImage.TYPE_INT_RGB) {
                    ImageReader reader = ImageIO.getImageReadersByFormatName("tiff").next();
                    reader.setInput(ImageIO.createImageInputStream(new ByteArrayInputStream(out.toByteArray())));
                    TIFFDirectory directory = TIFFDirectory.createFromMetadata(reader.getImageMetadata(0));
                    facts.fact("TIFF directory " + compression, directory.getTIFFField(BaselineTIFFTagSet.TAG_IMAGE_WIDTH).getAsInt(0) + " " + directory.getTIFFField(BaselineTIFFTagSet.TAG_COMPRESSION).getAsInt(0)
                        + " " + directory.getTIFFField(BaselineTIFFTagSet.TAG_PHOTOMETRIC_INTERPRETATION).getValueAsString(0));
                }
            }
        }
    }

    private static void images() {
        BaseMultiResolutionImage image = new BaseMultiResolutionImage(new BufferedImage(10, 10, 2), new BufferedImage(20, 20, 2), new BufferedImage(40, 40, 2));
        StringBuilder picked = new StringBuilder();
        for (int size : new int[] {1, 10, 11, 20, 39, 41}) picked.append(image.getResolutionVariant(size, size).getWidth(null)).append(' ');
        facts.fact("resolution variants", picked + " " + image.getWidth(null) + " " + image.getResolutionVariants().size());
        facts.outcome("negative variant", () -> image.getResolutionVariant(-1, 2));
        RenderingHints hints = new RenderingHints(null);
        hints.put(RenderingHints.KEY_RESOLUTION_VARIANT, RenderingHints.VALUE_RESOLUTION_VARIANT_BASE);
        facts.fact("hint", hints.get(RenderingHints.KEY_RESOLUTION_VARIANT) == RenderingHints.VALUE_RESOLUTION_VARIANT_BASE);
        facts.outcome("hint of another key", () -> hints.put(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_RENDER_SPEED));
        facts.outcome("contrast", () -> { hints.put(RenderingHints.KEY_TEXT_LCD_CONTRAST, 140); return "kept"; });
        facts.outcome("contrast out of range", () -> hints.put(RenderingHints.KEY_TEXT_LCD_CONTRAST, 90));
        facts.fact("display mode", new java.awt.DisplayMode(1, 2, 32, 60).equals(new java.awt.DisplayMode(1, 2, 32, 60)));
    }

    public static class Target {
        private String text = "";
        private int count;
        public void setText(String text) { this.text = text; }
        public String getText() { return text; }
        public void increment() { count++; }
    }

    private static void beans() throws Exception {
        Target target = new Target();
        ActionListener increment = EventHandler.create(ActionListener.class, target, "increment");
        increment.actionPerformed(new ActionEvent(target, 1, "x"));
        ActionListener copy = EventHandler.create(ActionListener.class, target, "text", "actionCommand");
        copy.actionPerformed(new ActionEvent(target, 1, "command"));
        facts.fact("EventHandler", target.count + " " + target.text + " " + increment.equals(increment) + " " + increment.equals(copy));
        facts.outcome("EventHandler without an action", () -> EventHandler.create(ActionListener.class, target, null));

        BeanContextSupport context = new BeanContextSupport();
        StringBuilder log = new StringBuilder();
        context.addBeanContextMembershipListener(new java.beans.beancontext.BeanContextMembershipListener() {
            @Override public void childrenAdded(java.beans.beancontext.BeanContextMembershipEvent e) { log.append("+").append(e.size()); }
            @Override public void childrenRemoved(java.beans.beancontext.BeanContextMembershipEvent e) { log.append("-").append(e.size()); }
        });
        context.add("one");
        context.add(new BeanContextSupport());
        context.remove("one");
        facts.fact("bean context", log + " " + context.size() + " " + context.contains("one"));
        BeanContextServicesSupport services = new BeanContextServicesSupport();
        java.beans.beancontext.BeanContextServiceProvider provider = new java.beans.beancontext.BeanContextServiceProvider() {
            @Override public Object getService(java.beans.beancontext.BeanContextServices s, Object requestor, Class serviceClass, Object selector) { return "service " + selector; }
            @Override public void releaseService(java.beans.beancontext.BeanContextServices s, Object requestor, Object service) { log.append(" released"); }
            @Override public Iterator getCurrentServiceSelectors(java.beans.beancontext.BeanContextServices s, Class serviceClass) { return Arrays.asList("a").iterator(); }
        };
        facts.fact("service added", services.addService(String.class, provider) + " " + services.hasService(String.class) + " " + services.hasService(Integer.class));
        java.beans.beancontext.BeanContextChildSupport child = new java.beans.beancontext.BeanContextChildSupport();
        services.add(child);
        facts.fact("service", services.getService(child, child, String.class, "a", e -> log.append(" revoked")));
        services.revokeService(String.class, provider, true);
        facts.fact("service log", log + " " + services.hasService(String.class));
    }

    private static void layout() {
        StringBuilder log = new StringBuilder();
        JPanel panel = new JPanel(new LayoutManager2() {
            @Override public void addLayoutComponent(Component c, Object constraints) {}
            @Override public Dimension maximumLayoutSize(Container target) { return new Dimension(70, 80); }
            @Override public float getLayoutAlignmentX(Container target) { return 0.25f; }
            @Override public float getLayoutAlignmentY(Container target) { return 0.75f; }
            @Override public void invalidateLayout(Container target) { log.append('i'); }
            @Override public void addLayoutComponent(String name, Component c) {}
            @Override public void removeLayoutComponent(Component c) {}
            @Override public Dimension preferredLayoutSize(Container parent) { return new Dimension(30, 40); }
            @Override public Dimension minimumLayoutSize(Container parent) { return new Dimension(3, 4); }
            @Override public void layoutContainer(Container parent) {}
        });
        JLabel child = new JLabel("x");
        panel.add(child);
        log.setLength(0);
        panel.invalidate();
        facts.fact("invalidating the container reaches the layout", log.length() > 0);
        facts.fact("layout answers", panel.getMaximumSize().width + "x" + panel.getMaximumSize().height + " " + panel.getAlignmentX() + " " + panel.getAlignmentY());
        Container awt = new Container();
        awt.setLayout(panel.getLayout());
        facts.fact("awt container", awt.getMaximumSize().width + " " + awt.getAlignmentX());

        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        for (float x : new float[] {0f, 1f}) {
            JComponentBox box = new JComponentBox(40, 10);
            box.setAlignmentX(x);
            row.add(box);
        }
        column.add(row);
        column.add(new JComponentBox(60, 10));
        column.add(Box.createVerticalStrut(5));
        column.setSize(200, 100);
        column.doLayout();
        row.doLayout();
        facts.fact("nested boxes", row.getAlignmentX() + " " + ContractFacts.rect(row.getBounds()) + " " + ContractFacts.rect(column.getComponent(1).getBounds())
            + " " + ContractFacts.rect(row.getComponent(0).getBounds()) + " " + ContractFacts.rect(row.getComponent(1).getBounds()));
    }

    private static final class JComponentBox extends javax.swing.JComponent {
        private static final long serialVersionUID = 1L;
        private final Dimension size;
        JComponentBox(int w, int h) { size = new Dimension(w, h); }
        @Override public Dimension getPreferredSize() { return size; }
        @Override public Dimension getMinimumSize() { return size; }
        @Override public Dimension getMaximumSize() { return size; }
    }

    private static void members() {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem("item");
        facts.fact("selected objects", Arrays.toString(item.getSelectedObjects()));
        item.setSelected(true);
        facts.fact("selected objects when selected", Arrays.toString(item.getSelectedObjects()));
        JSlider slider = new JSlider(0, 10, 4);
        AccessibleAction action = slider.getAccessibleContext().getAccessibleAction();
        facts.fact("slider actions", action.getAccessibleActionCount() + " " + action.doAccessibleAction(0) + " " + slider.getValue() + " " + action.getAccessibleActionDescription(1));
        facts.fact("accessible roles", new javax.swing.JToolTip().getAccessibleContext().getAccessibleRole() + " " + new javax.swing.JToolBar().getAccessibleContext().getAccessibleRole());
        JLayeredPane layered = new JLayeredPane();
        layered.setOpaque(true);
        layered.setBackground(java.awt.Color.RED);
        layered.setSize(4, 4);
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        layered.paint(image.createGraphics());
        facts.fact("layered pane background", Integer.toHexString(image.getRGB(1, 1)));
        facts.fact("button model group", new JButton().getModel().getGroup());
        FileSystemView view = FileSystemView.getFileSystemView();
        facts.outcome("system icon size", () -> view.getSystemIcon(new File("."), 0, 5));
        facts.outcome("system icon of null", () -> view.getSystemIcon(null, 5, 5));
        facts.outcome("system icon of a missing file", () -> view.getSystemIcon(new File("does-not-exist"), 5, 5));
        facts.outcome("link", () -> view.isLink(new File(".")) + " " + view.getLinkLocation(new File(".")));
        facts.outcome("link of null", () -> view.isLink(null));
        facts.outcome("print dialog without services", () -> ServiceUI.printDialog(null, 0, 0, null, null, null, null));
    }
}
