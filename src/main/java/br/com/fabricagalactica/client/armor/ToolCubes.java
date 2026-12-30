package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.tool.ToolKind;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** As caixas das ferramentas das constelações. As medidas seguem a textura: mude as duas juntas. */
final class ToolCubes {
    private ToolCubes() {}

    static ModelPart create(ToolKind kind) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        switch (kind) {
            case PICKAXE -> pickaxe(root);
            case SWORD -> sword(root);
            case BOW -> bow(root);
        }
        return LayerDefinition.create(mesh, 128, 64).bakeRoot();
    }

    private static PartPose pose(float x, float y, float z, float turn) {
        return PartPose.offsetAndRotation(x, y, z, 0, 0, (float) Math.toRadians(turn));
    }

    private static void pickaxe(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.9F, -8, -0.9F, 1.8F, 19.5F, 1.8F)
                .texOffs(54, 0).addBox(-1.1F, 4, -1.1F, 2.2F, 6, 2.2F)
                .texOffs(92, 22).addBox(-1.4F, 10, -1.4F, 2.8F, 1.2F, 2.8F)
                .texOffs(80, 29).addBox(-1.35F, 3.3F, -1.35F, 2.7F, 0.9F, 2.7F)
                .texOffs(68, 29).addBox(-1.25F, -3.8F, -1.25F, 2.5F, 0.8F, 2.5F)
                .texOffs(16, 22).addBox(-1.6F, -8, -1.6F, 3.2F, 1.1F, 3.2F)
                .texOffs(20, 29).addBox(-1.15F, -2.95F, -1.15F, 2.3F, 0.35F, 2.3F)
                .texOffs(24, 0).addBox(-2.5F, -12.9F, -1.9F, 5, 5, 3.8F)
                .texOffs(26, 34).addBox(-0.9F, -13.5F, -1.5F, 1.8F, 0.8F, 3)
                .texOffs(44, 34).addBox(-0.75F, 11.4F, -0.75F, 1.5F, 1.984F, 1.5F)
                .texOffs(0, 38).addBox(-0.525F, 13.256F, -0.525F, 1.05F, 0.96F, 1.05F)
                .texOffs(118, 38).addBox(-0.27F, 14.12F, -0.27F, 0.54F, 0.48F, 0.54F)
                .texOffs(112, 22).addBox(-0.85F, -16.028F, -0.85F, 1.7F, 2.728F, 1.7F)
                .texOffs(10, 34).addBox(-0.595F, -17.172F, -0.595F, 1.19F, 1.32F, 1.19F)
                .texOffs(74, 38).addBox(-0.306F, -17.7F, -0.306F, 0.612F, 0.66F, 0.612F), pose(0, 0, 0, 0));
        PartDefinition left1 = body.addOrReplaceChild("left1", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-3.8F, -1.6F, -1.3F, 3.8F, 3.2F, 2.6F)
                .texOffs(102, 0).addBox(-0.9F, -2, -1.65F, 0.9F, 4, 3.3F), pose(-2.4F, -10.6F, 0, -10));
        left1.addOrReplaceChild("leftc1", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-0.65F, -2.108F, -0.65F, 1.3F, 2.108F, 1.3F)
                .texOffs(40, 38).addBox(-0.455F, -2.992F, -0.455F, 0.91F, 1.02F, 0.91F)
                .texOffs(106, 38).addBox(-0.234F, -3.4F, -0.234F, 0.468F, 0.51F, 0.468F), pose(-2.2F, -1.3F, 0, -24));
        PartDefinition left2 = left1.addOrReplaceChild("left2", CubeListBuilder.create()
                .texOffs(32, 22).addBox(-3.4F, -1.3F, -1.05F, 3.4F, 2.6F, 2.1F)
                .texOffs(8, 22).addBox(-0.7F, -1.6F, -1.35F, 0.7F, 3.2F, 2.7F), pose(-3.6F, 0, 0, -17));
        left2.addOrReplaceChild("leftc2", CubeListBuilder.create()
                .texOffs(24, 38).addBox(-0.5F, -1.612F, -0.5F, 1, 1.612F, 1)
                .texOffs(82, 38).addBox(-0.35F, -2.288F, -0.35F, 0.7F, 0.78F, 0.7F)
                .texOffs(58, 38).addBox(-0.18F, -2.6F, -0.18F, 0.36F, 0.39F, 0.36F), pose(-2, -1, 0, -30));
        left2.addOrReplaceChild("left3", CubeListBuilder.create()
                .texOffs(72, 22).addBox(-1, -1.3F, -1.1F, 1, 2.6F, 2.2F)
                .texOffs(8, 29).addBox(-4.148F, -0.95F, -0.95F, 3.348F, 1.9F, 1.9F)
                .texOffs(18, 34).addBox(-5.552F, -0.665F, -0.665F, 1.62F, 1.33F, 1.33F)
                .texOffs(90, 38).addBox(-6.2F, -0.342F, -0.342F, 0.81F, 0.684F, 0.684F), pose(-3.2F, 0, 0, -17));
        PartDefinition right1 = body.addOrReplaceChild("right1", CubeListBuilder.create()
                .texOffs(112, 0).addBox(0, -1.6F, -1.3F, 3.8F, 3.2F, 2.6F)
                .texOffs(102, 0).addBox(0, -2, -1.65F, 0.9F, 4, 3.3F), pose(2.4F, -10.6F, 0, 10));
        right1.addOrReplaceChild("rightc1", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-0.65F, -2.108F, -0.65F, 1.3F, 2.108F, 1.3F)
                .texOffs(40, 38).addBox(-0.455F, -2.992F, -0.455F, 0.91F, 1.02F, 0.91F)
                .texOffs(106, 38).addBox(-0.234F, -3.4F, -0.234F, 0.468F, 0.51F, 0.468F), pose(2.2F, -1.3F, 0, 24));
        PartDefinition right2 = right1.addOrReplaceChild("right2", CubeListBuilder.create()
                .texOffs(32, 22).addBox(0, -1.3F, -1.05F, 3.4F, 2.6F, 2.1F)
                .texOffs(8, 22).addBox(0, -1.6F, -1.35F, 0.7F, 3.2F, 2.7F), pose(3.6F, 0, 0, 17));
        right2.addOrReplaceChild("rightc2", CubeListBuilder.create()
                .texOffs(24, 38).addBox(-0.5F, -1.612F, -0.5F, 1, 1.612F, 1)
                .texOffs(82, 38).addBox(-0.35F, -2.288F, -0.35F, 0.7F, 0.78F, 0.7F)
                .texOffs(58, 38).addBox(-0.18F, -2.6F, -0.18F, 0.36F, 0.39F, 0.36F), pose(2, -1, 0, 30));
        right2.addOrReplaceChild("right3", CubeListBuilder.create()
                .texOffs(72, 22).addBox(0, -1.3F, -1.1F, 1, 2.6F, 2.2F)
                .texOffs(8, 29).addBox(0.8F, -0.95F, -0.95F, 3.348F, 1.9F, 1.9F)
                .texOffs(18, 34).addBox(3.932F, -0.665F, -0.665F, 1.62F, 1.33F, 1.33F)
                .texOffs(90, 38).addBox(5.39F, -0.342F, -0.342F, 0.81F, 0.684F, 0.684F), pose(3.2F, 0, 0, 17));
    }

    private static void sword(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-0.85F, 3, -0.85F, 1.7F, 6.5F, 1.7F)
                .texOffs(80, 22).addBox(-1.15F, 9.2F, -1.15F, 2.3F, 1.1F, 2.3F)
                .texOffs(32, 29).addBox(-1.05F, 6, -1.05F, 2.1F, 0.6F, 2.1F)
                .texOffs(44, 29).addBox(-1.15F, 2.5F, -1.15F, 2.3F, 0.9F, 2.3F)
                .texOffs(74, 0).addBox(-2.1F, -1.5F, -1.5F, 4.2F, 4.2F, 3)
                .texOffs(88, 34).addBox(-1.5F, -2.4F, -1, 3, 1, 2)
                .texOffs(8, 0).addBox(-1.6F, -15.7F, -0.55F, 3.2F, 13.5F, 1.1F)
                .texOffs(20, 0).addBox(-2.55F, -14.6F, -0.35F, 1, 11.4F, 0.7F)
                .texOffs(20, 0).addBox(1.55F, -14.6F, -0.35F, 1, 11.4F, 0.7F)
                .texOffs(70, 34).addBox(-1.95F, -16.1F, -0.35F, 3.9F, 1.6F, 0.7F)
                .texOffs(80, 34).addBox(-1.3F, -17.5F, -0.3F, 2.6F, 1.5F, 0.6F)
                .texOffs(98, 34).addBox(-0.7F, -18.9F, -0.25F, 1.4F, 1.5F, 0.5F)
                .texOffs(8, 38).addBox(-0.3F, -20, -0.2F, 0.6F, 1.2F, 0.4F)
                .texOffs(64, 34).addBox(-0.45F, -17.3F, -0.6F, 0.9F, 1.7F, 1.2F)
                .texOffs(36, 34).addBox(-0.75F, 10.2F, -0.75F, 1.5F, 1.736F, 1.5F)
                .texOffs(120, 34).addBox(-0.525F, 11.824F, -0.525F, 1.05F, 0.84F, 1.05F)
                .texOffs(110, 38).addBox(-0.27F, 12.58F, -0.27F, 0.54F, 0.42F, 0.54F), pose(0, 0, 0, 0));
        PartDefinition left1 = body.addOrReplaceChild("left1", CubeListBuilder.create()
                .texOffs(116, 29).addBox(-3, -0.9F, -0.85F, 3, 1.8F, 1.7F)
                .texOffs(64, 22).addBox(-0.6F, -1.2F, -1.1F, 0.6F, 2.4F, 2.2F), pose(-1.9F, 0.6F, 0, 14));
        PartDefinition left2 = left1.addOrReplaceChild("left2", CubeListBuilder.create()
                .texOffs(52, 34).addBox(-1, -0.8F, -0.75F, 1, 1.6F, 1.5F)
                .texOffs(0, 34).addBox(-3.032F, -0.6F, -0.6F, 2.232F, 1.2F, 1.2F)
                .texOffs(44, 38).addBox(-3.968F, -0.42F, -0.42F, 1.08F, 0.84F, 0.84F)
                .texOffs(114, 38).addBox(-4.4F, -0.216F, -0.216F, 0.54F, 0.432F, 0.432F), pose(-2.8F, 0, 0, 30));
        left1.addOrReplaceChild("leftc1", CubeListBuilder.create()
                .texOffs(16, 38).addBox(-0.45F, -1.426F, -0.45F, 0.9F, 1.426F, 0.9F)
                .texOffs(78, 38).addBox(-0.315F, -2.024F, -0.315F, 0.63F, 0.69F, 0.63F)
                .texOffs(54, 38).addBox(-0.162F, -2.3F, -0.162F, 0.324F, 0.345F, 0.324F), pose(-1.7F, -0.8F, 0, -8));
        body.addOrReplaceChild("leftc2", CubeListBuilder.create()
                .texOffs(12, 38).addBox(-0.4F, -1.488F, -0.4F, 0.8F, 1.488F, 0.8F)
                .texOffs(70, 38).addBox(-0.28F, -2.112F, -0.28F, 0.56F, 0.72F, 0.56F)
                .texOffs(50, 38).addBox(-0.144F, -2.4F, -0.144F, 0.288F, 0.36F, 0.288F), pose(-2.2F, -5.2F, 0, -38));
        body.addOrReplaceChild("leftc3", CubeListBuilder.create()
                .texOffs(32, 38).addBox(-0.325F, -1.178F, -0.325F, 0.65F, 1.178F, 0.65F)
                .texOffs(102, 38).addBox(-0.227F, -1.672F, -0.227F, 0.455F, 0.57F, 0.455F)
                .texOffs(94, 38).addBox(-0.117F, -1.9F, -0.117F, 0.234F, 0.285F, 0.234F), pose(-2.3F, -9.8F, 0, -32));
        PartDefinition right1 = body.addOrReplaceChild("right1", CubeListBuilder.create()
                .texOffs(116, 29).addBox(0, -0.9F, -0.85F, 3, 1.8F, 1.7F)
                .texOffs(64, 22).addBox(0, -1.2F, -1.1F, 0.6F, 2.4F, 2.2F), pose(1.9F, 0.6F, 0, -14));
        PartDefinition right2 = right1.addOrReplaceChild("right2", CubeListBuilder.create()
                .texOffs(52, 34).addBox(0, -0.8F, -0.75F, 1, 1.6F, 1.5F)
                .texOffs(0, 34).addBox(0.8F, -0.6F, -0.6F, 2.232F, 1.2F, 1.2F)
                .texOffs(44, 38).addBox(2.888F, -0.42F, -0.42F, 1.08F, 0.84F, 0.84F)
                .texOffs(114, 38).addBox(3.86F, -0.216F, -0.216F, 0.54F, 0.432F, 0.432F), pose(2.8F, 0, 0, -30));
        right1.addOrReplaceChild("rightc1", CubeListBuilder.create()
                .texOffs(16, 38).addBox(-0.45F, -1.426F, -0.45F, 0.9F, 1.426F, 0.9F)
                .texOffs(78, 38).addBox(-0.315F, -2.024F, -0.315F, 0.63F, 0.69F, 0.63F)
                .texOffs(54, 38).addBox(-0.162F, -2.3F, -0.162F, 0.324F, 0.345F, 0.324F), pose(1.7F, -0.8F, 0, 8));
        body.addOrReplaceChild("rightc2", CubeListBuilder.create()
                .texOffs(12, 38).addBox(-0.4F, -1.488F, -0.4F, 0.8F, 1.488F, 0.8F)
                .texOffs(70, 38).addBox(-0.28F, -2.112F, -0.28F, 0.56F, 0.72F, 0.56F)
                .texOffs(50, 38).addBox(-0.144F, -2.4F, -0.144F, 0.288F, 0.36F, 0.288F), pose(2.2F, -5.2F, 0, 38));
        body.addOrReplaceChild("rightc3", CubeListBuilder.create()
                .texOffs(32, 38).addBox(-0.325F, -1.178F, -0.325F, 0.65F, 1.178F, 0.65F)
                .texOffs(102, 38).addBox(-0.227F, -1.672F, -0.227F, 0.455F, 0.57F, 0.455F)
                .texOffs(94, 38).addBox(-0.117F, -1.9F, -0.117F, 0.234F, 0.285F, 0.234F), pose(2.3F, -9.8F, 0, 32));
    }

    private static void bow(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(42, 0).addBox(-1.1F, -2.6F, -1.1F, 2.2F, 5.2F, 2.2F)
                .texOffs(104, 29).addBox(-1.4F, 2.4F, -1.4F, 2.8F, 0.9F, 2.8F)
                .texOffs(104, 29).addBox(-1.4F, -3.3F, -1.4F, 2.8F, 0.9F, 2.8F)
                .texOffs(46, 22).addBox(-2.6F, -1.35F, -1.35F, 1.7F, 2.7F, 2.7F)
                .texOffs(58, 34).addBox(-3.3F, -0.6F, -0.6F, 0.9F, 1.2F, 1.2F), pose(0, 0, 0, 0));
        PartDefinition top1 = body.addOrReplaceChild("top1", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-1.15F, -4.4F, -1.05F, 2.3F, 4.4F, 2.1F)
                .texOffs(92, 29).addBox(-1.4F, -0.7F, -1.3F, 2.8F, 0.7F, 2.6F), pose(0, -3, 0, 4));
        top1.addOrReplaceChild("topc1", CubeListBuilder.create()
                .texOffs(120, 22).addBox(-0.6F, -2.108F, -0.6F, 1.2F, 2.108F, 1.2F)
                .texOffs(36, 38).addBox(-0.42F, -2.992F, -0.42F, 0.84F, 1.02F, 0.84F)
                .texOffs(98, 38).addBox(-0.216F, -3.4F, -0.216F, 0.432F, 0.51F, 0.432F), pose(-1, -2.2F, 0, -52));
        PartDefinition top2 = top1.addOrReplaceChild("top2", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-0.95F, -4.4F, -0.9F, 1.9F, 4.4F, 1.8F)
                .texOffs(56, 29).addBox(-1.2F, -0.6F, -1.15F, 2.4F, 0.6F, 2.3F), pose(0, -4.2F, 0, 24));
        top2.addOrReplaceChild("topc2", CubeListBuilder.create()
                .texOffs(28, 38).addBox(-0.5F, -1.798F, -0.5F, 1, 1.798F, 1)
                .texOffs(86, 38).addBox(-0.35F, -2.552F, -0.35F, 0.7F, 0.87F, 0.7F)
                .texOffs(62, 38).addBox(-0.18F, -2.9F, -0.18F, 0.36F, 0.435F, 0.36F), pose(-0.8F, -2.2F, 0, -46));
        PartDefinition top3 = top2.addOrReplaceChild("top3", CubeListBuilder.create()
                .texOffs(56, 22).addBox(-0.75F, -3.2F, -0.7F, 1.5F, 3.2F, 1.4F)
                .texOffs(112, 34).addBox(-1, -0.6F, -0.95F, 2, 0.6F, 1.9F), pose(0, -4.2F, 0, 26));
        top3.addOrReplaceChild("top4", CubeListBuilder.create()
                .texOffs(104, 34).addBox(-0.8F, -0.8F, -0.8F, 1.6F, 0.8F, 1.6F)
                .texOffs(104, 22).addBox(-0.65F, -3.08F, -0.65F, 1.3F, 2.48F, 1.3F)
                .texOffs(20, 38).addBox(-0.455F, -4.12F, -0.455F, 0.91F, 1.2F, 0.91F)
                .texOffs(66, 38).addBox(-0.234F, -4.6F, -0.234F, 0.468F, 0.6F, 0.468F), pose(0, -3, 0, -60));
        PartDefinition low1 = body.addOrReplaceChild("low1", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-1.15F, 0, -1.05F, 2.3F, 4.4F, 2.1F)
                .texOffs(92, 29).addBox(-1.4F, 0, -1.3F, 2.8F, 0.7F, 2.6F), pose(0, 3, 0, -4));
        low1.addOrReplaceChild("lowc1", CubeListBuilder.create()
                .texOffs(120, 22).addBox(-0.6F, 0, -0.6F, 1.2F, 2.108F, 1.2F)
                .texOffs(36, 38).addBox(-0.42F, 1.972F, -0.42F, 0.84F, 1.02F, 0.84F)
                .texOffs(98, 38).addBox(-0.216F, 2.89F, -0.216F, 0.432F, 0.51F, 0.432F), pose(-1, 2.2F, 0, 52));
        PartDefinition low2 = low1.addOrReplaceChild("low2", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-0.95F, 0, -0.9F, 1.9F, 4.4F, 1.8F)
                .texOffs(56, 29).addBox(-1.2F, 0, -1.15F, 2.4F, 0.6F, 2.3F), pose(0, 4.2F, 0, -24));
        low2.addOrReplaceChild("lowc2", CubeListBuilder.create()
                .texOffs(28, 38).addBox(-0.5F, 0, -0.5F, 1, 1.798F, 1)
                .texOffs(86, 38).addBox(-0.35F, 1.682F, -0.35F, 0.7F, 0.87F, 0.7F)
                .texOffs(62, 38).addBox(-0.18F, 2.465F, -0.18F, 0.36F, 0.435F, 0.36F), pose(-0.8F, 2.2F, 0, 46));
        PartDefinition low3 = low2.addOrReplaceChild("low3", CubeListBuilder.create()
                .texOffs(56, 22).addBox(-0.75F, 0, -0.7F, 1.5F, 3.2F, 1.4F)
                .texOffs(112, 34).addBox(-1, 0, -0.95F, 2, 0.6F, 1.9F), pose(0, 4.2F, 0, -26));
        low3.addOrReplaceChild("low4", CubeListBuilder.create()
                .texOffs(104, 34).addBox(-0.8F, 0, -0.8F, 1.6F, 0.8F, 1.6F)
                .texOffs(104, 22).addBox(-0.65F, 0.6F, -0.65F, 1.3F, 2.48F, 1.3F)
                .texOffs(20, 38).addBox(-0.455F, 2.92F, -0.455F, 0.91F, 1.2F, 0.91F)
                .texOffs(66, 38).addBox(-0.234F, 4, -0.234F, 0.468F, 0.6F, 0.468F), pose(0, 3, 0, 60));
    }
}
