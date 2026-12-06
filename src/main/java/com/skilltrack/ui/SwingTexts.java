package com.skilltrack.ui;

import java.awt.event.KeyEvent;
import java.util.List;
import javax.swing.UIManager;

/**
 * Texts of the standard Swing dialogs (option panes and file choosers) in the interface language.
 * Swing reads them from {@link UIManager} in the language of the operating system, which mixed
 * English labels such as "Look In" into a French interface. They are installed with the theme and
 * again after each language change; dialogs opened afterwards use the new texts.
 */
final class SwingTexts {
  /** FileChooser keys translated in the bundles under {@code filechooser.<suffix>}. */
  static final List<String> FILE_CHOOSER_KEYS =
      List.of(
          "lookInLabelText",
          "saveInLabelText",
          "fileNameLabelText",
          "folderNameLabelText",
          "filesOfTypeLabelText",
          "upFolderToolTipText",
          "upFolderAccessibleName",
          "homeFolderToolTipText",
          "homeFolderAccessibleName",
          "newFolderToolTipText",
          "newFolderAccessibleName",
          "listViewButtonToolTipText",
          "listViewButtonAccessibleName",
          "detailsViewButtonToolTipText",
          "detailsViewButtonAccessibleName",
          "viewMenuButtonToolTipText",
          "viewMenuButtonAccessibleName",
          "viewMenuLabelText",
          "refreshActionLabelText",
          "newFolderActionLabelText",
          "listViewActionLabelText",
          "detailsViewActionLabelText",
          "fileNameHeaderText",
          "fileSizeHeaderText",
          "fileTypeHeaderText",
          "fileDateHeaderText",
          "fileAttrHeaderText",
          "fileSizeKiloBytes",
          "fileSizeMegaBytes",
          "fileSizeGigaBytes",
          "acceptAllFileFilterText",
          "fileDescriptionText",
          "directoryDescriptionText",
          "openDialogTitleText",
          "saveDialogTitleText",
          "openButtonText",
          "saveButtonText",
          "cancelButtonText",
          "directoryOpenButtonText",
          "updateButtonText",
          "helpButtonText",
          "openButtonToolTipText",
          "saveButtonToolTipText",
          "cancelButtonToolTipText",
          "directoryOpenButtonToolTipText",
          "updateButtonToolTipText",
          "helpButtonToolTipText",
          "newFolderErrorText",
          "newFolderErrorSeparator",
          "newFolderParentDoesntExistTitleText",
          "newFolderParentDoesntExistText",
          "renameErrorTitleText",
          "renameErrorText",
          "renameErrorFileExistsText",
          "other.newFolder",
          "other.newFolder.subsequent",
          "win32.newFolder",
          "win32.newFolder.subsequent");

  /** Mnemonic key, label key: the mnemonic is the first letter of the translated label. */
  private static final String[][] FILE_CHOOSER_MNEMONICS = {
    {"lookInLabelMnemonic", "lookInLabelText"},
    {"saveInLabelMnemonic", "saveInLabelText"},
    {"fileNameLabelMnemonic", "fileNameLabelText"},
    {"folderNameLabelMnemonic", "folderNameLabelText"},
    {"filesOfTypeLabelMnemonic", "filesOfTypeLabelText"},
    {"openButtonMnemonic", "openButtonText"},
    {"saveButtonMnemonic", "saveButtonText"},
    {"cancelButtonMnemonic", "cancelButtonText"},
    {"directoryOpenButtonMnemonic", "directoryOpenButtonText"},
    {"updateButtonMnemonic", "updateButtonText"},
    {"helpButtonMnemonic", "helpButtonText"},
  };

  private SwingTexts() {}

  static void install() {
    UIManager.put("OptionPane.yesButtonText", Messages.get("option.yes"));
    UIManager.put("OptionPane.noButtonText", Messages.get("option.no"));
    UIManager.put("OptionPane.okButtonText", Messages.get("option.ok"));
    UIManager.put("OptionPane.cancelButtonText", Messages.get("option.cancel"));
    for (String key : FILE_CHOOSER_KEYS)
      UIManager.put("FileChooser." + key, Messages.get("filechooser." + key));
    for (String[] mnemonic : FILE_CHOOSER_MNEMONICS)
      UIManager.put(
          "FileChooser." + mnemonic[0], mnemonicOf(Messages.get("filechooser." + mnemonic[1])));
  }

  static Integer mnemonicOf(String label) {
    for (char character : label.toCharArray()) {
      int code = KeyEvent.getExtendedKeyCodeForChar(Character.toUpperCase(character));
      if (Character.isLetter(character) && code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z)
        return code;
    }
    return 0;
  }
}
