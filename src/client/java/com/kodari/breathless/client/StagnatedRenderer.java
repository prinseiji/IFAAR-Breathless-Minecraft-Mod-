package com.kodari.breathless.client;

import com.kodari.breathless.Breathless;
import com.kodari.breathless.Stagnated;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class StagnatedRenderer extends MobRenderer<Stagnated, StagnatedRenderState, StagnatedModel> {
   private static final Identifier TEXTURE = Breathless.id("textures/entity/stagnated.png");
   private static final Identifier ELIJAH = Breathless.id("textures/entity/elijah.png");
   private static final Identifier ELIJAH_RAGE = Breathless.id("textures/entity/elijah_rage.png");

   public StagnatedRenderer(EntityRendererProvider.Context context) {
      super(context, new StagnatedModel(context.bakeLayer(StagnatedModel.LAYER)), 0.5F);
      StagnatedModel[] armorModels = new StagnatedModel[4];
      for (int i = 0; i < 4; i++) {
         armorModels[i] = new StagnatedModel(context.bakeLayer(StagnatedModel.ARMOR_LAYERS[i]));
      }
      this.addLayer(new ItemInHandLayer<>(this));
      this.addLayer(new StagnatedArmorLayer(this, armorModels, context.getEquipmentRenderer()));
   }

   private static ItemStack parrySword;
   private static ItemStack heavyAxe;
   /** Placeholder for the adrenaline syringe (no model yet): an end rod. */
   private static ItemStack syringe;
   private static ItemStack swordDown;
   private static ItemStack pearl;

   @Override
   public StagnatedRenderState createRenderState() {
      return new StagnatedRenderState();
   }

   @Override
   public void extractRenderState(Stagnated entity, StagnatedRenderState state, float partialTick) {
      super.extractRenderState(entity, state, partialTick);
      ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, this.itemModelResolver, partialTick);
      // Everything it carries is held in the LEFT hand (its dominant hand): the soldier's weapon (main hand) or the excavator's tool (off hand).
      ItemStack held = entity.getOffhandItem().isEmpty() ? entity.getMainHandItem() : entity.getOffhandItem();
      if (entity.getOffhandItem().is(net.minecraft.world.item.Items.SHIELD)) {
         // His shield is in the right hand, the sword stays in the left.
         ItemStack shield = entity.getOffhandItem();
         held = entity.getMainHandItem();
         state.rightHandItemStack = shield;
         this.itemModelResolver.updateForLiving(state.rightHandItemState, shield, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
      } else {
         state.rightHandItemStack = ItemStack.EMPTY;
         state.rightHandItemState.clear();
      }
      boolean macePose = (entity.xbKind >= 9 && entity.xbKind <= 11) || entity.xbKind == 19;
      if (entity.isElijah() && entity.xbKind == 13) {
         if (syringe == null) {
            // END_ROD is only the carrier: the item_model component swaps in the adrenaline shot picture (assets/breathless/items/adrenaline_shot.json).
            syringe = new ItemStack(net.minecraft.world.item.Items.END_ROD);
            syringe.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, com.kodari.breathless.Breathless.id("adrenaline_shot"));
         }
         held = syringe;
      }
      if (entity.isElijah() && (macePose || entity.xbKind == 12 || entity.isParrying())) {
         // Both parries are done with Eli's Sword, not the weapon he fights with.
         if (parrySword == null) {
            parrySword = new ItemStack(com.kodari.breathless.ModItems.ELI_SWORD);
         }
         held = parrySword;
         if (entity.xbKind == 12 && entity.xbClock >= 60) {
            // From 3 s into the stab the blade turns around to point at him (same sword, another model, see items/eli_sword_down.json).
            if (swordDown == null) {
               swordDown = new ItemStack(com.kodari.breathless.ModItems.ELI_SWORD);
               swordDown.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, com.kodari.breathless.Breathless.id("eli_sword_down"));
            }
            held = swordDown;
         }
      }
      if (entity.pearlTicks > 0) {
         // The anti-stuck teleport: he holds an ender pearl in his left hand while he winds up.
         if (pearl == null) {
            pearl = new ItemStack(net.minecraft.world.item.Items.ENDER_PEARL);
         }
         held = pearl;
      }
      if (entity.isElijah() && (entity.xbKind == 17 || entity.xbKind == 18 || entity.previewName().equals("eli.HEAVY"))) {
         // The heavy swing is done with an axe.
         if (heavyAxe == null) {
            heavyAxe = new ItemStack(net.minecraft.world.item.Items.DIAMOND_AXE);
         }
         held = heavyAxe;
      }
      boolean rightHanded = entity.isElijah() && (held.is(net.minecraft.tags.ItemTags.SWORDS) || held.is(net.minecraft.tags.ItemTags.AXES));
      if ((macePose || rightHanded) && !entity.getOffhandItem().is(net.minecraft.world.item.Items.SHIELD)) {
         // The mace parry raises the RIGHT arm, so the sword is in that hand for the whole parry.
         state.rightHandItemStack = held;
         this.itemModelResolver.updateForLiving(state.rightHandItemState, held, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
         state.leftHandItemStack = ItemStack.EMPTY;
         state.leftHandItemState.clear();
      } else {
         state.leftHandItemStack = held;
         this.itemModelResolver.updateForLiving(state.leftHandItemState, held, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
      }
      state.aggressive = entity.isAggressive();
      state.attack = entity.getAttackAnim(partialTick);
      state.hurt = entity.hurtTime > 0 ? 1.0F - Math.max(0.0F, (entity.hurtTime - partialTick) / 10.0F) : -1.0F;
      state.emerge = entity.emergeClock >= 0 ? (entity.emergeClock + partialTick) / 20.0F : -1.0F;
      state.armoring = entity.armoringClock >= 0 ? (entity.armoringClock + partialTick) / 20.0F : -1.0F;
      state.armor[0] = entity.getItemBySlot(EquipmentSlot.HEAD).copy();
      state.armor[1] = entity.getItemBySlot(EquipmentSlot.CHEST).copy();
      state.armor[2] = entity.getItemBySlot(EquipmentSlot.LEGS).copy();
      state.armor[3] = entity.getItemBySlot(EquipmentSlot.FEET).copy();
      state.mining = entity.mineClock >= 0 ? (entity.mineClock + partialTick) / 20.0F : -1.0F;
      state.placing = entity.placeClock >= 0 ? (entity.placeClock + partialTick) / 20.0F : -1.0F;
      state.shield = entity.shieldClock >= 0 ? (entity.shieldClock + partialTick) / 20.0F : -1.0F;
      state.spotArmed = entity.spotArmedClock >= 0 ? (entity.spotArmedClock + partialTick) / 20.0F : -1.0F;
      state.unarm = entity.unarmClock >= 0 ? (entity.unarmClock + partialTick) / 20.0F : -1.0F;
      state.wind = entity.windClock >= 0 ? (entity.windClock + partialTick) / 20.0F : -1.0F;
      state.smash = entity.smashClock >= 0 ? (entity.smashClock + partialTick) / 20.0F : -1.0F;
      state.clutch = entity.clutchClock >= 0 ? (entity.clutchClock + partialTick) / 20.0F : -1.0F;
      state.flying = entity.flying;
      state.enrage = entity.enrageClock >= 0 ? (entity.enrageClock + partialTick) / 20.0F : -1.0F;
      state.shieldUp = entity.shieldUpClock >= 0 ? (entity.shieldUpClock + partialTick) / 20.0F : -1.0F;
      state.shieldDis = entity.shieldDisClock >= 0 ? (entity.shieldDisClock + partialTick) / 20.0F : -1.0F;
      state.shieldHit = entity.shieldHitClock >= 0 ? (entity.shieldHitClock + partialTick) / 20.0F : -1.0F;
      state.guard = entity.getOffhandItem().is(net.minecraft.world.item.Items.SHIELD);
      state.elijah = entity.isElijah();
      state.preview = entity.previewName();
      state.previewTime = (entity.tickCount + partialTick) / 20.0F;
      net.minecraft.world.phys.Vec3 vel = entity.getDeltaMovement();
      net.minecraft.world.phys.Vec3 look = entity.getViewVector(partialTick);
      state.inWater = entity.isInWater();
      state.swimming = entity.isSwimming();
      state.falling = !entity.onGround() && !entity.isInWater() && vel.y < -0.25;
      state.backwards = vel.x * vel.x + vel.z * vel.z > 0.0004 && vel.x * look.x + vel.z * look.z < -0.2 * Math.sqrt(vel.x * vel.x + vel.z * vel.z) * Math.sqrt(look.x * look.x + look.z * look.z);
      state.raging = entity.isRaging();
      state.swordBlock = entity.isParrying();
      state.xbKind = entity.xbKind;
      state.xbTime = entity.xbClock >= 0 ? (entity.xbClock + partialTick) / 20.0F : 0.0F;
      state.spot = entity.spotClock >= 0 ? (entity.spotClock + partialTick) / 20.0F : -1.0F;
   }

   @Override
   public Identifier getTextureLocation(StagnatedRenderState state) {
      return state.elijah ? (state.raging ? ELIJAH_RAGE : ELIJAH) : TEXTURE;
   }
}
