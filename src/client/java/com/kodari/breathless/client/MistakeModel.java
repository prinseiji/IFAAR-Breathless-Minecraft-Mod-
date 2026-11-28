package com.kodari.breathless.client;

import com.kodari.breathless.Breathless;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import com.kodari.breathless.Mistake;

/** The Mistake: bones and cubes straight from Mistake.bbmodel (generated), poses from its clips. */
public class MistakeModel extends EntityModel<MistakeRenderState> {
   public static final ModelLayerLocation LAYER = new ModelLayerLocation(Breathless.id("mistake"), "main");
   private static final String[][] PATHS = {
         {"all"},
         {"all", "fur1"},
         {"all", "fur2"},
         {"all", "fur3"},
         {"all", "fur4"},
         {"all", "middle_left_leg"},
         {"all", "middle_right_leg"},
         {"all", "front_right_leg"},
         {"all", "front_left_leg"},
         {"all", "head"},
         {"all", "head", "upper_beak"},
         {"all", "head", "upper_beak", "nose"},
         {"all", "head", "lower_beak"}
   };
   private final Map<String, ModelPart> bones = new HashMap<>();
   private final float[] tmp = new float[3];

   public MistakeModel(ModelPart root) {
      super(root);
      for (String[] path : PATHS) {
         ModelPart part = root;
         for (String segment : path) {
            part = part.getChild(segment);
         }
         this.bones.put(path[path.length - 1], part);
      }
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition mesh = new MeshDefinition();
      PartDefinition root = mesh.getRoot();
      PartDefinition g_all = root.addOrReplaceChild("all", CubeListBuilder.create(), PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
      PartDefinition g_fur1 = g_all.addOrReplaceChild("fur1", CubeListBuilder.create(), PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
      g_fur1.addOrReplaceChild("fur1_cube", CubeListBuilder.create().texOffs(137, 43).addBox(-6F, 0F, -9.5F, 12F, 0F, 19F, new CubeDeformation(0F)), PartPose.offsetAndRotation(-2F, 0F, -9.5F, 0F, 0F, 0F));
      PartDefinition g_fur2 = g_all.addOrReplaceChild("fur2", CubeListBuilder.create(), PartPose.offsetAndRotation(-2F, 0F, 7.5F, 0F, 0F, 0F));
      g_fur2.addOrReplaceChild("fur2_cube", CubeListBuilder.create().texOffs(72, 156).addBox(-6F, 0F, -9.5F, 12F, 0F, 19F, new CubeDeformation(0F)), PartPose.offsetAndRotation(0F, 0F, 0F, 0F, -3.09796F, 0F));
      PartDefinition g_fur3 = g_all.addOrReplaceChild("fur3", CubeListBuilder.create(), PartPose.offsetAndRotation(7F, 0F, -0.5F, 0F, 0F, 0F));
      g_fur3.addOrReplaceChild("fur3_cube", CubeListBuilder.create().texOffs(1, 154).addBox(-6F, 0F, -9.5F, 12F, 0F, 19F, new CubeDeformation(0F)), PartPose.offsetAndRotation(0F, 0F, 0F, 0F, -1.1781F, 0F));
      PartDefinition g_fur4 = g_all.addOrReplaceChild("fur4", CubeListBuilder.create(), PartPose.offsetAndRotation(-10.91266F, 0F, -0.65971F, 0F, 0F, 0F));
      g_fur4.addOrReplaceChild("fur4_cube", CubeListBuilder.create().texOffs(36, 155).addBox(-6F, 0F, -9.5F, 12F, 0F, 19F, new CubeDeformation(0F)), PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.22173F, 0F));
      PartDefinition g_middle_left_leg = g_all.addOrReplaceChild("middle_left_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(-13.32304F, -4.54137F, 4.84524F, 0F, 0F, 0F));
      g_middle_left_leg.addOrReplaceChild("middle_left_leg_cube", CubeListBuilder.create().texOffs(0, 79).addBox(-3.5F, -13F, -4F, 7F, 18F, 8F, new CubeDeformation(0F)), PartPose.offsetAndRotation(1.82304F, -3.45863F, -0.84524F, -2.92844F, -0.04686F, 0.47495F));
      PartDefinition g_middle_right_leg = g_all.addOrReplaceChild("middle_right_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(8.19393F, -3.36153F, 9.50997F, 0F, 0F, 0F));
      g_middle_right_leg.addOrReplaceChild("middle_right_leg_cube", CubeListBuilder.create().texOffs(0, 79).addBox(-3.5F, -13F, -4F, 7F, 18F, 8F, new CubeDeformation(0F)), PartPose.offsetAndRotation(-0.69393F, -3.63847F, -1.50997F, -2.75378F, 0.05943F, -0.1642F));
      PartDefinition g_front_right_leg = g_all.addOrReplaceChild("front_right_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(9.3944F, -3.14895F, -8.26747F, 0F, 0F, 0F));
      g_front_right_leg.addOrReplaceChild("front_right_leg_cube", CubeListBuilder.create().texOffs(0, 81).addBox(-3.5F, -11F, -4F, 7F, 16F, 8F, new CubeDeformation(0F)), PartPose.offsetAndRotation(-0.8944F, -2.85105F, 0.26747F, 3.05231F, 0.01312F, -0.30516F));
      PartDefinition g_front_left_leg = g_all.addOrReplaceChild("front_left_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(-8.4289F, -3.10864F, -15.0602F, 0F, 0F, 0F));
      g_front_left_leg.addOrReplaceChild("front_left_leg_cube", CubeListBuilder.create().texOffs(0, 78).addBox(-3.5F, -14F, -4F, 7F, 19F, 8F, new CubeDeformation(0F)), PartPose.offsetAndRotation(0.9289F, -3.89136F, 2.0602F, 2.66568F, 0.03759F, 0.21495F));
      PartDefinition g_head = g_all.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
      PartDefinition g_upper_beak = g_head.addOrReplaceChild("upper_beak", CubeListBuilder.create(), PartPose.offsetAndRotation(-2F, -3F, -1.5F, 0F, 0F, 0F));
      PartDefinition g_nose = g_upper_beak.addOrReplaceChild("nose", CubeListBuilder.create(), PartPose.offsetAndRotation(0.69905F, 0F, 7.04362F, 0F, 0F, 0F));
      g_nose.addOrReplaceChild("nose_cube", CubeListBuilder.create().texOffs(12, 45).addBox(-3.5F, -1F, -4.5F, 9F, 2F, 9F, new CubeDeformation(0F)), PartPose.offsetAndRotation(-0.99905F, 0F, -0.04362F, -1.5708F, -0.04363F, 0F));
      g_upper_beak.addOrReplaceChild("upper_beak_cube", CubeListBuilder.create().texOffs(12, 57).addBox(-3.5F, -6F, -4.5F, 9F, 7F, 9F, new CubeDeformation(0F)), PartPose.offsetAndRotation(0F, 0F, 0F, -1.5708F, -0.04363F, 0F));
      PartDefinition g_lower_beak = g_head.addOrReplaceChild("lower_beak", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.49425F, -1.8362F, -5.84793F, 0F, 0F, 0F));
      g_lower_beak.addOrReplaceChild("lower_beak_cube", CubeListBuilder.create().texOffs(64, 63).addBox(-3.5F, -6F, -4.5F, 9F, 6F, 9F, new CubeDeformation(0F)), PartPose.offsetAndRotation(-1.50575F, 0.8362F, -2.65207F, -1.26095F, 0.16638F, 0.05297F));
      return LayerDefinition.create(mesh, 192, 192);
   }

   private void apply(StagnatedAnims.Clip clip, float seconds) {
      float t = clip.time(seconds);
      for (StagnatedAnims.Track track : clip.tracks()) {
         ModelPart part = this.bones.get(track.bone());
         if (part == null) {
            continue;
         }
         track.sample(t, this.tmp);
         switch (track.channel()) {
            case 0 -> {
               part.xRot += this.tmp[0];
               part.yRot += this.tmp[1];
               part.zRot += this.tmp[2];
            }
            case 1 -> {
               part.x += this.tmp[0];
               part.y += this.tmp[1];
               part.z += this.tmp[2];
            }
            default -> {
               part.xScale *= this.tmp[0];
               part.yScale *= this.tmp[1];
               part.zScale *= this.tmp[2];
            }
         }
      }
   }

   @Override
   public void setupAnim(MistakeRenderState state) {
      super.setupAnim(state);
      this.resetPose();
      float s = state.stateSeconds;
      if (state.deathSeconds >= 0.0F) {
         this.apply(MistakeAnims.DEATH, Math.min(state.deathSeconds, MistakeAnims.DEATH.length()));
         return;
      }
      // A flinch, only while it is just standing or chasing.
      if (state.hitSeconds >= 0.0F && state.hitSeconds < MistakeAnims.HURT.length()
            && (state.state == Mistake.HUNT || state.state == Mistake.IDLE)) {
         this.apply(MistakeAnims.HURT, state.hitSeconds);
         return;
      }
      switch (state.state) {
         // Underground it is not drawn at all; the pose is just the clip's last frame.
         case Mistake.BURROWED -> this.apply(MistakeAnims.BURROW, MistakeAnims.BURROW.length());
         case Mistake.EMERGE -> this.apply(MistakeAnims.EMERGE, Math.min(s, MistakeAnims.EMERGE.length()));
         case Mistake.BURROW -> this.apply(MistakeAnims.BURROW, Math.min(s, MistakeAnims.BURROW.length()));
         case Mistake.ATTACK -> this.apply(MistakeAnims.ATTACK, Math.min(s, MistakeAnims.ATTACK.length()));
         default -> this.apply(MistakeAnims.IDLE, state.ageInTicks / 20.0F);
      }
   }
}
