package forge.screens.deckeditor.views;

import javax.swing.JPanel;

import forge.gui.framework.DragCell;
import forge.gui.framework.DragTab;
import forge.gui.framework.EDocID;
import forge.gui.framework.IVDoc;
import forge.item.InventoryItem;
import forge.itemmanager.ItemManager;
import forge.itemmanager.ItemManagerContainer;
import forge.screens.deckeditor.controllers.CCardCatalog;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

/**
 * Assembles Swing components of card catalog in deck editor.
 *
 * <br><br><i>(V at beginning of class name denotes a view class.)</i>
 *
 */
public enum VCardCatalog implements IVDoc<CCardCatalog> {
    SINGLETON_INSTANCE;

    // Fields used with interface IVDoc
    private DragCell parentCell;
    final Localizer localizer = Localizer.getInstance();
    private final DragTab tab = new DragTab(localizer.getMessage("lblCardCatalog"));

    private final ItemManagerContainer itemManagerContainer = new ItemManagerContainer();
    /** Room above the card list for an editor that needs it, such as the Winston piles. Empty and hidden by default. */
    private final JPanel pnlExtra = new JPanel(new MigLayout("insets 0, gap 0, fill, hidemode 3"));
    private ItemManager<? extends InventoryItem> itemManager;

    //========== Constructor
    /** */
    VCardCatalog() {
    }

    //========== Overridden from IVDoc

    @Override
    public EDocID getDocumentID() {
        return EDocID.EDITOR_CATALOG;
    }

    @Override
    public DragTab getTabLabel() {
        return tab;
    }

    @Override
    public CCardCatalog getLayoutControl() {
        return CCardCatalog.SINGLETON_INSTANCE;
    }

    @Override
    public void setParentCell(final DragCell cell0) {
        this.parentCell = cell0;
    }

    @Override
    public DragCell getParentCell() {
        return this.parentCell;
    }

    @Override
    public void populate() {
        final JPanel parentBody = parentCell.getBody();
        parentBody.setLayout(new MigLayout("insets 5, gap 0, wrap, hidemode 3"));
        pnlExtra.setOpaque(false);
        pnlExtra.setVisible(false);
        parentBody.add(pnlExtra, "growx, hidemode 3");
        parentBody.add(itemManagerContainer, "push, grow");
    }

    /** Shows {@code content} above the card list, or hides the area when it is null. */
    public void setExtra(final javax.swing.JComponent content) {
        pnlExtra.removeAll();
        if (content != null) {
            pnlExtra.add(content, "growx");
        }
        pnlExtra.setVisible(content != null);
        pnlExtra.revalidate();
        pnlExtra.repaint();
    }

    public ItemManager<? extends InventoryItem> getItemManager() {
        return this.itemManager;
    }

    public void setItemManager(final ItemManager<? extends InventoryItem> itemManager0) {
        if (this.itemManager == itemManager0) { return; }
        this.itemManager = itemManager0;
        itemManagerContainer.setItemManager(itemManager0);
    }
}
