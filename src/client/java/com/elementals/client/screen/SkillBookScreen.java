package com.elementals.client.screen;

import com.elementals.ability.BendKey;
import com.elementals.client.ModKeys;
import com.elementals.item.ModComponents;
import com.elementals.item.SkillBookItem;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Reading screen for a skill book: the text pages, then the vague sequence hint of this copy.
 * Opening the last page tells the server, which teaches the ability. See docs/Items/Skill Books.md.
 */
public class SkillBookScreen extends BookViewScreen {
	private final SkillBookItem book;
	private final int pageCount;
	private int page;
	private boolean sent;

	private SkillBookScreen(SkillBookItem book, List<Component> pages) {
		super(new BookAccess(pages));
		this.book = book;
		this.pageCount = pages.size();
	}

	public static SkillBookScreen open(SkillBookItem book, ItemStack stack) {
		List<Component> pages = new ArrayList<>();
		for (int i = 1; i <= SkillBookItem.TEXT_PAGES; i++) pages.add(Component.translatable(book.pageKey(i)));
		// An ability without a sequence (the Ice Wall) explains how to do it instead of a key hint.
		pages.add(book.ability().hasSequence() ? hintPage(stack.get(ModComponents.BOOK_HINT)) : Component.translatable(book.pageKey(SkillBookItem.TEXT_PAGES + 1)));
		return new SkillBookScreen(book, pages);
	}

	private static Component hintPage(List<Integer> hint) {
		if (hint == null || hint.isEmpty()) return Component.translatable("book.elementals.hint.unknown");
		MutableComponent keys = Component.empty();
		for (int i = 0; i < hint.size(); i++) {
			if (i > 0) keys.append("  ");
			int key = hint.get(i);
			keys.append(key == 0 ? Component.literal("?") : ModKeys.forBendKey(BendKey.values()[key - 1]).getTranslatedKeyMessage());
		}
		String type = hint.contains(0) ? "missing" : "order";
		return Component.translatable("book.elementals.hint." + type, keys);
	}

	@Override
	protected void pageForward() {
		super.pageForward();
		page = Math.min(page + 1, pageCount - 1);
		if (page == pageCount - 1 && !sent) {
			sent = true;
			ClientPlayNetworking.send(new ModNetworking.ReadSkillBook(book.ability().id()));
		}
	}

	@Override
	protected void pageBack() {
		super.pageBack();
		page = Math.max(page - 1, 0);
	}
}
