package com.marrybye.neorism.client.render.item;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import com.marrybye.neorism.common.items.ItemUmbrella;

/** Umbrellas of all colours, made of the black one while the game loads its textures. */
public final class UmbrellaTextures implements JsonModelItemRenderer.ITextureResolver {

    private static final ResourceLocation BLACK = new ResourceLocation("neorism", "textures/item/umbrella.png");

    private final ResourceLocation[] textures = new ResourceLocation[ItemUmbrella.COLOR_COUNT];

    @Override
    public ResourceLocation resolveTexture(ItemStack stack) {
        int color = ItemUmbrella.getColor(stack);
        if (color == 0) return BLACK;
        if (textures[color] == null) {
            textures[color] = new ResourceLocation("neorism", "umbrella/" + color);
            Minecraft.getMinecraft()
                .getTextureManager()
                .loadTexture(textures[color], new DyedTexture(ItemDye.field_150922_c[color]));
        }
        return textures[color];
    }

    /** Is painted again whenever the resource packs change. */
    private static final class DyedTexture extends AbstractTexture {

        /** The cloth has only dark greys between these; stick and handle are brown and golden. */
        private static final int DARKEST = 0x0A;
        private static final int BRIGHTEST = 0x21;
        private static final float SHADOW = 0.65F;

        private final int dye;

        private DyedTexture(int dye) {
            this.dye = dye;
        }

        @Override
        public void loadTexture(IResourceManager manager) throws IOException {
            deleteGlTexture();
            InputStream in = manager.getResource(BLACK)
                .getInputStream();
            BufferedImage image;
            try {
                image = ImageIO.read(in);
            } finally {
                in.close();
            }
            BufferedImage dyed = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++) dyed.setRGB(x, y, paint(image.getRGB(x, y)));
            TextureUtil.uploadTextureImage(getGlTextureId(), dyed);
        }

        private int paint(int color) {
            int light = color & 255;
            if (light != (color >> 8 & 255) || light != (color >> 16 & 255) || light > BRIGHTEST) return color;
            float place = Math.max(0.0F, (float) (light - DARKEST) / (BRIGHTEST - DARKEST));
            float shade = SHADOW + (1.0F - SHADOW) * place;
            return color & 0xFF000000 | (int) ((dye >> 16 & 255) * shade) << 16
                | (int) ((dye >> 8 & 255) * shade) << 8
                | (int) ((dye & 255) * shade);
        }
    }
}
