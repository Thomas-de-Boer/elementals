package com.elementals.item;

import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * A skill book that teaches one ability. A few pages: what it is, when to use it, and a vague hint for the
 * sequence (3 of the 4 keys, or all 4 in the wrong order), rolled once per copy. Opening the last page teaches
 * the ability. The book is not used up. See docs/Items/Skill Books.md.
 */
public class SkillBookItem extends Item {
	/** Pages from the language file: book.elementals.&lt;ability&gt;.page.1 ... N. The hint page comes after them. */
	public static final int TEXT_PAGES = 2;

	/** Set by the client entrypoint: opens the reading screen. Does nothing on a dedicated server. */
	public static BiConsumer<SkillBookItem, ItemStack> openScreen = (item, stack) -> {
	};

	private final Ability ability;

	public SkillBookItem(Ability ability, Properties properties) {
		super(properties);
		this.ability = ability;
	}

	public Ability ability() {
		return ability;
	}

	public String pageKey(int page) {
		return "book.elementals." + ability.id().getPath() + ".page." + page;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			openScreen.accept(this, stack);
		} else {
			ensureHint(stack, level.getRandom());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack itemStack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		ensureHint(itemStack, level.getRandom());
	}

	/** Rolls this copy's hint the first time it is needed, so loot and commands don't have to. */
	public void ensureHint(ItemStack stack, RandomSource random) {
		if (!stack.has(ModComponents.BOOK_HINT)) stack.set(ModComponents.BOOK_HINT, rollHint(ability.sequence(), random));
	}

	/** Half the time 3 of the keys with one hidden (0), otherwise all keys in a wrong order. */
	static List<Integer> rollHint(List<BendKey> sequence, RandomSource random) {
		if (sequence.isEmpty()) return List.of();
		List<Integer> keys = new ArrayList<>();
		for (BendKey key : sequence) keys.add(key.ordinal() + 1);
		boolean canShuffle = keys.stream().distinct().count() > 1;
		if (!canShuffle || random.nextBoolean()) {
			keys.set(random.nextInt(keys.size()), 0);
			return keys;
		}
		List<Integer> correct = List.copyOf(keys);
		java.util.Random shuffler = new java.util.Random(random.nextLong());
		do {
			Collections.shuffle(keys, shuffler);
		} while (keys.equals(correct));
		return keys;
	}
}
