package com.skilltrack.ui;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import javax.swing.JComponent;
import javax.swing.TransferHandler;

/** Drag source carrying the identifier of a challenge card. */
final class DefiTransferHandler extends TransferHandler {
  static final DataFlavor DEFI_ID_FLAVOR = new DataFlavor(Long.class, "SkillTrack Challenge ID");

  private final long defiId;

  DefiTransferHandler(long defiId) {
    this.defiId = defiId;
  }

  @Override
  public int getSourceActions(JComponent c) {
    return MOVE;
  }

  @Override
  protected Transferable createTransferable(JComponent c) {
    return new Transferable() {
      @Override
      public DataFlavor[] getTransferDataFlavors() {
        return new DataFlavor[] {DEFI_ID_FLAVOR};
      }

      @Override
      public boolean isDataFlavorSupported(DataFlavor flavor) {
        return DEFI_ID_FLAVOR.equals(flavor);
      }

      @Override
      public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
        if (!DEFI_ID_FLAVOR.equals(flavor)) throw new UnsupportedFlavorException(flavor);
        return defiId;
      }
    };
  }
}
