package com.nibblenerds.unitedminecraft.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Tells the game's instructions apart from the rest of what it narrates. Vanilla files an item's
 * tooltip under the same element type as "Press Tab to navigate", so the type cannot say which is
 * which; the translation key can. Instructions are the game's {@code narration.*.usage} and
 * {@code narrator.screen.usage} strings and the chat screen's usage line: how to operate a widget,
 * never what it is or what it holds.
 */
public final class NarrationHints {
	private NarrationHints() {
	}

	/** Whether this translation key is one of the game's operating instructions. */
	public static boolean isInstructionKey(String key) {
		if (key == null) {
			return false;
		}
		if (key.equals("chat_screen.usage")) {
			return true;
		}
		return (key.startsWith("narration.") || key.startsWith("narrator."))
				&& (key.endsWith(".usage") || key.contains(".usage."));
	}

	/**
	 * The checkbox state a checkbox's instruction carries, or null if this is not one. Vanilla says
	 * whether a checkbox is ticked only through "Press Enter to uncheck" / "...to check", so dropping
	 * the instruction would drop the state with it.
	 *
	 * @return TRUE if checked, FALSE if not, null otherwise
	 */
	public static Boolean checkboxState(Component text) {
		if (text != null && text.getContents() instanceof TranslatableContents translatable) {
			String key = translatable.getKey();
			if (key.startsWith("narration.checkbox.usage.")) {
				if (key.endsWith(".uncheck")) {
					return Boolean.TRUE;
				}
				if (key.endsWith(".check")) {
					return Boolean.FALSE;
				}
			}
		}
		return null;
	}

	/** Whether this text is, as a whole, one of those instructions. */
	public static boolean isInstruction(Component text) {
		return text != null && text.getContents() instanceof TranslatableContents translatable
				&& isInstructionKey(translatable.getKey());
	}

	/** Whether every part is an instruction, so that leaving the lot out loses no information. */
	public static boolean allInstructions(Component... parts) {
		if (parts.length == 0) {
			return false;
		}
		for (Component part : parts) {
			if (!isInstruction(part)) {
				return false;
			}
		}
		return true;
	}
}
