package br.com.fabricagalactica.client.armor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.item.ArmorItem;

/** As caixas da Armadura das Constelações, em cima do boneco do jogo. As medidas seguem a textura: mude as duas juntas. */
final class ArmorCubes {
    private ArmorCubes() {}

    /** O boneco sem caixa nenhuma. */
    static MeshDefinition empty() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        for (String part : new String[] {"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) {
            root.addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
        }
        return mesh;
    }

    /** {@code small}: com as peças miúdas, que de longe ninguém vê. */
    static LayerDefinition create(ArmorItem.Type piece, boolean small) {
        MeshDefinition mesh = empty();
        PartDefinition root = mesh.getRoot();
        switch (piece) {
            case HELMET -> helmet(root, small);
            case CHESTPLATE -> chestplate(root, small);
            case LEGGINGS -> leggings(root, small);
            case BOOTS -> boots(root, small);
            default -> throw new IllegalArgumentException(piece.getName());
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static void helmet(PartDefinition root, boolean small) {
        CubeListBuilder head = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5, -9.3F, -5, 10, 10, 10)
                .texOffs(88, 34).addBox(-0.75F, -9.8F, -1, 1.5F, 0.6F, 6.2F)
                .texOffs(120, 44).addBox(-5.1F, -11.428F, -1.7F, 1.4F, 2.728F, 1.4F)
                .texOffs(120, 44).addBox(3.7F, -11.428F, -1.7F, 1.4F, 2.728F, 1.4F)
                .texOffs(0, 51).addBox(-6.05F, -9.38F, -0.05F, 1.3F, 2.48F, 1.3F)
                .texOffs(0, 51).addBox(4.75F, -9.38F, -0.05F, 1.3F, 2.48F, 1.3F);
        if (small) {
            head
                .texOffs(114, 44).addBox(-0.6F, -9.6F, 4.75F, 1.2F, 3.4F, 0.6F)
                .texOffs(52, 51).addBox(-0.5F, -6.4F, 5, 1, 1.75F, 0.6F)
                .texOffs(56, 51).addBox(-0.5F, -4.95F, -5.8F, 1, 1.75F, 0.7F)
                .texOffs(58, 56).addBox(-1.35F, -4.6F, -5.6F, 0.85F, 0.85F, 0.6F)
                .texOffs(58, 56).addBox(0.5F, -4.6F, -5.6F, 0.85F, 0.85F, 0.6F)
                .texOffs(16, 56).addBox(-2.6F, -5.2F, -5.5F, 1.35F, 0.75F, 0.5F)
                .texOffs(16, 56).addBox(1.25F, -5.2F, -5.5F, 1.35F, 0.75F, 0.5F)
                .texOffs(22, 56).addBox(-3.75F, -5.6F, -5.5F, 1.25F, 0.75F, 0.5F)
                .texOffs(22, 56).addBox(2.5F, -5.6F, -5.5F, 1.25F, 0.75F, 0.5F)
                .texOffs(60, 51).addBox(-3.75F, -7, -5.5F, 0.65F, 1.5F, 0.5F)
                .texOffs(60, 51).addBox(3.1F, -7, -5.5F, 0.65F, 1.5F, 0.5F)
                .texOffs(16, 51).addBox(-5.6F, -6.6F, -5.2F, 0.75F, 3.5F, 0.75F)
                .texOffs(16, 51).addBox(4.85F, -6.6F, -5.2F, 0.75F, 3.5F, 0.75F)
                .texOffs(34, 51).addBox(-5.3F, -3.3F, -5.35F, 0.75F, 3, 0.6F)
                .texOffs(34, 51).addBox(4.55F, -3.3F, -5.35F, 0.75F, 3, 0.6F)
                .texOffs(38, 51).addBox(-5.55F, -6.6F, -4.5F, 0.6F, 0.75F, 2.5F)
                .texOffs(38, 51).addBox(4.95F, -6.6F, -4.5F, 0.6F, 0.75F, 2.5F)
                .texOffs(64, 51).addBox(-4.862F, -12.572F, -1.462F, 0.924F, 1.188F, 0.924F)
                .texOffs(64, 51).addBox(3.938F, -12.572F, -1.462F, 0.924F, 1.188F, 0.924F)
                .texOffs(62, 56).addBox(-4.638F, -13.1F, -1.238F, 0.476F, 0.572F, 0.476F)
                .texOffs(62, 56).addBox(4.162F, -13.1F, -1.238F, 0.476F, 0.572F, 0.476F)
                .texOffs(68, 51).addBox(-5.829F, -10.42F, 0.171F, 0.858F, 1.08F, 0.858F)
                .texOffs(68, 51).addBox(4.971F, -10.42F, 0.171F, 0.858F, 1.08F, 0.858F)
                .texOffs(66, 56).addBox(-5.621F, -10.9F, 0.379F, 0.442F, 0.52F, 0.442F)
                .texOffs(66, 56).addBox(5.179F, -10.9F, 0.379F, 0.442F, 0.52F, 0.442F);
        }
        root.addOrReplaceChild("head", head, PartPose.offset(0, 0, 0));
    }

    private static void chestplate(PartDefinition root, boolean small) {
        CubeListBuilder body = CubeListBuilder.create()
                .texOffs(40, 0).addBox(-4.5F, -0.25F, -2.75F, 9, 12.5F, 5.5F)
                .texOffs(54, 34).addBox(-4.75F, 0, -3.1F, 9.5F, 1, 6.2F)
                .texOffs(20, 51).addBox(-0.75F, 8.6F, -3.5F, 1.5F, 2.25F, 1)
                .texOffs(20, 51).addBox(-0.75F, 8.6F, 2.5F, 1.5F, 2.25F, 1);
        if (small) {
            body
                .texOffs(114, 51).addBox(-4, -0.35F, -3.4F, 2.75F, 0.75F, 0.75F)
                .texOffs(114, 51).addBox(1.25F, -0.35F, -3.4F, 2.75F, 0.75F, 0.75F)
                .texOffs(28, 56).addBox(-2, 0.25F, -3.45F, 1.25F, 0.75F, 0.75F)
                .texOffs(28, 56).addBox(0.75F, 0.25F, -3.45F, 1.25F, 0.75F, 0.75F)
                .texOffs(46, 51).addBox(-0.9F, 0.75F, -3.5F, 1.8F, 1.5F, 0.75F)
                .texOffs(70, 56).addBox(-0.5F, 0.9F, -3.8F, 1, 1, 0.5F)
                .texOffs(34, 56).addBox(-3.75F, 9, -3.2F, 2, 0.75F, 0.75F)
                .texOffs(34, 56).addBox(1.75F, 9, -3.2F, 2, 0.75F, 0.75F)
                .texOffs(28, 56).addBox(-2, 9.5F, -3.3F, 1.25F, 0.75F, 0.75F)
                .texOffs(28, 56).addBox(0.75F, 9.5F, -3.3F, 1.25F, 0.75F, 0.75F)
                .texOffs(34, 56).addBox(-3.75F, 9, 2.45F, 2, 0.75F, 0.75F)
                .texOffs(34, 56).addBox(1.75F, 9, 2.45F, 2, 0.75F, 0.75F)
                .texOffs(28, 56).addBox(-2, 9.5F, 2.55F, 1.25F, 0.75F, 0.75F)
                .texOffs(28, 56).addBox(0.75F, 9.5F, 2.55F, 1.25F, 0.75F, 0.75F)
                .texOffs(94, 51).addBox(-2, -0.3F, 2.5F, 4, 0.75F, 0.75F);
        }
        root.addOrReplaceChild("body", body, PartPose.offset(0, 0, 0));
        CubeListBuilder right_arm = CubeListBuilder.create()
                .texOffs(70, 0).addBox(-3.6F, -2.4F, -2.5F, 5, 12.5F, 5)
                .texOffs(88, 20).addBox(-4.4F, -3.4F, -3, 5.25F, 3.5F, 6)
                .texOffs(106, 34).addBox(-4.75F, -0.4F, -3.3F, 1.25F, 0.75F, 6.6F)
                .texOffs(0, 44).addBox(-4.1F, 3.3F, -2.9F, 3, 1, 5.8F)
                .texOffs(8, 51).addBox(-3.1F, -5.532F, -0.7F, 1.4F, 2.232F, 1.4F);
        if (small) {
            right_arm
                .texOffs(114, 51).addBox(-4.4F, 0.1F, -3.35F, 2.75F, 0.75F, 0.75F)
                .texOffs(114, 51).addBox(-4.4F, 0.1F, 2.6F, 2.75F, 0.75F, 0.75F)
                .texOffs(74, 56).addBox(-2.862F, -6.468F, -0.462F, 0.924F, 0.972F, 0.924F)
                .texOffs(78, 56).addBox(-2.638F, -6.9F, -0.238F, 0.476F, 0.468F, 0.476F)
                .texOffs(26, 51).addBox(-4.275F, -4.874F, -2.575F, 1.15F, 1.674F, 1.15F)
                .texOffs(82, 56).addBox(-4.08F, -5.576F, -2.38F, 0.759F, 0.729F, 0.759F)
                .texOffs(86, 56).addBox(-3.896F, -5.9F, -2.196F, 0.391F, 0.351F, 0.391F)
                .texOffs(26, 51).addBox(-4.275F, -4.874F, 1.425F, 1.15F, 1.674F, 1.15F)
                .texOffs(82, 56).addBox(-4.08F, -5.576F, 1.621F, 0.759F, 0.729F, 0.759F)
                .texOffs(86, 56).addBox(-3.896F, -5.9F, 1.804F, 0.391F, 0.351F, 0.391F);
        }
        root.addOrReplaceChild("right_arm", right_arm, PartPose.offset(-5, 2, 0));
        CubeListBuilder left_arm = CubeListBuilder.create()
                .texOffs(90, 0).addBox(-1.4F, -2.4F, -2.5F, 5, 12.5F, 5)
                .texOffs(0, 34).addBox(-0.85F, -3.4F, -3, 5.25F, 3.5F, 6)
                .texOffs(106, 34).addBox(3.5F, -0.4F, -3.3F, 1.25F, 0.75F, 6.6F)
                .texOffs(0, 44).addBox(1.1F, 3.3F, -2.9F, 3, 1, 5.8F)
                .texOffs(8, 51).addBox(1.7F, -5.532F, -0.7F, 1.4F, 2.232F, 1.4F);
        if (small) {
            left_arm
                .texOffs(114, 51).addBox(1.65F, 0.1F, -3.35F, 2.75F, 0.75F, 0.75F)
                .texOffs(114, 51).addBox(1.65F, 0.1F, 2.6F, 2.75F, 0.75F, 0.75F)
                .texOffs(74, 56).addBox(1.938F, -6.468F, -0.462F, 0.924F, 0.972F, 0.924F)
                .texOffs(78, 56).addBox(2.162F, -6.9F, -0.238F, 0.476F, 0.468F, 0.476F)
                .texOffs(26, 51).addBox(3.125F, -4.874F, -2.575F, 1.15F, 1.674F, 1.15F)
                .texOffs(82, 56).addBox(3.321F, -5.576F, -2.38F, 0.759F, 0.729F, 0.759F)
                .texOffs(86, 56).addBox(3.505F, -5.9F, -2.196F, 0.391F, 0.351F, 0.391F)
                .texOffs(26, 51).addBox(3.125F, -4.874F, 1.425F, 1.15F, 1.674F, 1.15F)
                .texOffs(82, 56).addBox(3.321F, -5.576F, 1.621F, 0.759F, 0.729F, 0.759F)
                .texOffs(86, 56).addBox(3.505F, -5.9F, 1.804F, 0.391F, 0.351F, 0.391F);
        }
        root.addOrReplaceChild("left_arm", left_arm, PartPose.offset(5, 2, 0));
    }

    private static void leggings(PartDefinition root, boolean small) {
        CubeListBuilder body = CubeListBuilder.create()
                .texOffs(24, 34).addBox(-4.4F, 9.6F, -2.6F, 8.8F, 2.6F, 5.2F);
        if (small) {
            body
                .texOffs(104, 51).addBox(-1.75F, 9.75F, -3, 3.5F, 0.75F, 0.6F)
                .texOffs(40, 56).addBox(-4.5F, 9.6F, -2.95F, 2, 0.75F, 0.6F)
                .texOffs(40, 56).addBox(2.5F, 9.6F, -2.95F, 2, 0.75F, 0.6F)
                .texOffs(0, 56).addBox(-4.5F, 9.6F, 2.35F, 3, 0.75F, 0.6F)
                .texOffs(0, 56).addBox(1.5F, 9.6F, 2.35F, 3, 0.75F, 0.6F);
        }
        root.addOrReplaceChild("body", body, PartPose.offset(0, 0, 0));
        CubeListBuilder right_leg = CubeListBuilder.create()
                .texOffs(0, 20).addBox(-2.45F, -0.15F, -2.4F, 4.5F, 9, 4.75F)
                .texOffs(66, 44).addBox(-2.3F, 4.4F, -3.1F, 4, 4.5F, 1);
        if (small) {
            right_leg
                .texOffs(8, 56).addBox(-1.4F, 4.1F, -3.4F, 2.2F, 0.6F, 0.9F)
                .texOffs(18, 44).addBox(-2.6F, 5.2F, -2.6F, 0.5F, 0.75F, 5.1F);
        }
        root.addOrReplaceChild("right_leg", right_leg, PartPose.offset(-1.9F, 12, 0));
        CubeListBuilder left_leg = CubeListBuilder.create()
                .texOffs(20, 20).addBox(-2.05F, -0.15F, -2.42F, 4.5F, 9, 4.75F)
                .texOffs(76, 44).addBox(-1.7F, 4.4F, -3.12F, 4, 4.5F, 1);
        if (small) {
            left_leg
                .texOffs(8, 56).addBox(-0.8F, 4.1F, -3.42F, 2.2F, 0.6F, 0.9F)
                .texOffs(18, 44).addBox(2.1F, 5.2F, -2.62F, 0.5F, 0.75F, 5.1F);
        }
        root.addOrReplaceChild("left_leg", left_leg, PartPose.offset(1.9F, 12, 0));
    }

    private static void boots(PartDefinition root, boolean small) {
        CubeListBuilder right_leg = CubeListBuilder.create()
                .texOffs(40, 20).addBox(-2.85F, 7.3F, -2.6F, 5.25F, 5, 5.25F)
                .texOffs(86, 44).addBox(-2.6F, 9.5F, -4.4F, 4.75F, 2.75F, 2)
                .texOffs(46, 44).addBox(-2.6F, 12.1F, -2.4F, 4.7F, 0.3F, 4.8F);
        if (small) {
            right_leg
                .texOffs(90, 56).addBox(-2, 11.6F, -4.7F, 1, 0.7F, 0.5F)
                .texOffs(46, 56).addBox(0.6F, 11.6F, -4.7F, 1.25F, 0.7F, 0.5F)
                .texOffs(52, 56).addBox(-1, 11.4F, -4.65F, 1.6F, 0.8F, 0.35F)
                .texOffs(80, 51).addBox(-3.1F, 7, -2.8F, 5.6F, 0.75F, 0.75F)
                .texOffs(80, 51).addBox(-3.1F, 7, 2.1F, 5.6F, 0.75F, 0.75F)
                .texOffs(32, 44).addBox(-3.2F, 7, -2.8F, 0.6F, 0.75F, 5.6F)
                .texOffs(72, 51).addBox(-3.8F, 6.616F, -0.1F, 1, 1.984F, 1)
                .texOffs(94, 56).addBox(-3.63F, 5.784F, 0.07F, 0.66F, 0.864F, 0.66F)
                .texOffs(98, 56).addBox(-3.47F, 5.4F, 0.23F, 0.34F, 0.416F, 0.34F)
                .texOffs(76, 51).addBox(-3.75F, 7.988F, 1.25F, 0.9F, 1.612F, 0.9F)
                .texOffs(102, 56).addBox(-3.597F, 7.312F, 1.403F, 0.594F, 0.702F, 0.594F)
                .texOffs(106, 56).addBox(-3.453F, 7, 1.547F, 0.306F, 0.338F, 0.306F);
        }
        root.addOrReplaceChild("right_leg", right_leg, PartPose.offset(-1.9F, 12, 0));
        CubeListBuilder left_leg = CubeListBuilder.create()
                .texOffs(64, 20).addBox(-2.4F, 7.3F, -2.62F, 5.25F, 5, 5.25F)
                .texOffs(100, 44).addBox(-2.15F, 9.5F, -4.42F, 4.75F, 2.75F, 2)
                .texOffs(46, 44).addBox(-2.1F, 12.1F, -2.42F, 4.7F, 0.3F, 4.8F);
        if (small) {
            left_leg
                .texOffs(90, 56).addBox(1, 11.6F, -4.72F, 1, 0.7F, 0.5F)
                .texOffs(46, 56).addBox(-1.85F, 11.6F, -4.72F, 1.25F, 0.7F, 0.5F)
                .texOffs(52, 56).addBox(-0.6F, 11.4F, -4.67F, 1.6F, 0.8F, 0.35F)
                .texOffs(80, 51).addBox(-2.5F, 7, -2.82F, 5.6F, 0.75F, 0.75F)
                .texOffs(80, 51).addBox(-2.5F, 7, 2.08F, 5.6F, 0.75F, 0.75F)
                .texOffs(32, 44).addBox(2.6F, 7, -2.82F, 0.6F, 0.75F, 5.6F)
                .texOffs(72, 51).addBox(2.8F, 6.616F, -0.12F, 1, 1.984F, 1)
                .texOffs(94, 56).addBox(2.97F, 5.784F, 0.05F, 0.66F, 0.864F, 0.66F)
                .texOffs(98, 56).addBox(3.13F, 5.4F, 0.21F, 0.34F, 0.416F, 0.34F)
                .texOffs(76, 51).addBox(2.85F, 7.988F, 1.23F, 0.9F, 1.612F, 0.9F)
                .texOffs(102, 56).addBox(3.003F, 7.312F, 1.383F, 0.594F, 0.702F, 0.594F)
                .texOffs(106, 56).addBox(3.147F, 7, 1.527F, 0.306F, 0.338F, 0.306F);
        }
        root.addOrReplaceChild("left_leg", left_leg, PartPose.offset(1.9F, 12, 0));
    }
}
