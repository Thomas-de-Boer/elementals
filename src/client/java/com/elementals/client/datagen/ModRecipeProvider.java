package com.elementals.client.datagen;

import com.elementals.item.ModItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;

import java.util.concurrent.CompletableFuture;

/** Crafting recipes. Run the runDatagen task after changing this. */
public class ModRecipeProvider extends FabricRecipeProvider {
	public ModRecipeProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, BootstrapContext<Recipe<?>> recipes,
												  BootstrapContext<Advancement> advancements) {
		return new RecipeProvider(recipes, advancements) {
			@Override
			public void buildRecipes() {
				// Water Pouch: leather in a U shape with string on top. See docs/Items/Water Pouch.md.
				shaped(RecipeCategory.TOOLS, ModItems.WATER_POUCH)
						.pattern(" S ")
						.pattern("L L")
						.pattern("LLL")
						.define('S', Items.STRING)
						.define('L', Items.LEATHER)
						.unlockedBy("has_leather", has(Items.LEATHER))
						.save(output);
			}
		};
	}

	@Override
	public String getName() {
		return "Elementals recipes";
	}
}
