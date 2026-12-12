import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Dessine toutes les textures du golem fermier, sans partir d'aucune image du jeu :
 * le golem de paille (une texture par couleur de nez, sans la boule d'antenne), l'œuf d'apparition et l'icône du mod.
 * Seul le découpage de la texture (quelle zone va sur quelle face) suit le modèle du golem de cuivre.
 *
 * Usage : java tools/Textures.java src/main/resources/assets/golemfermier [docs]
 * Avec le second argument, écrit aussi l'icône en 512 × 512 dans ce dossier (icon-512.png), pour la page Modrinth.
 */
public class Textures {
	// Paille, du plus sombre au plus clair.
	static final int[] STRAW = {0x6e5218, 0x8a6a1f, 0xa8842c, 0xc49d3a, 0xd9b44a, 0xe8c962, 0xf3dc8a};
	// Ficelle.
	static final int[] TWINE = {0x3f2814, 0x5a3a1e, 0x734d29, 0x8a6236};
	// Brindille de l'antenne.
	static final int[] TWIG = {0x4a3418, 0x654823, 0x7e5c2e};
	static final int EYE = 0x2b200c;

	/** Couleur du nez par spécialisation : teinte (degrés), saturation, luminosité. */
	static final Object[][] NOSES = {
			{"farmer_golem", 0, 1.0, 0.80},
			{"farmer_golem_potato", 30, 0.65, 0.50},
			{"farmer_golem_carrot", 28, 1.0, 0.85},
			{"farmer_golem_beetroot", 330, 0.95, 0.68},
			{"farmer_golem_sugar_cane", 100, 0.6, 0.90},
			{"farmer_golem_bamboo", 140, 1.0, 0.75},
	};

	public static void main(String[] args) throws Exception {
		File assets = new File(args[0]);
		File entity = new File(assets, "textures/entity");
		BufferedImage base = null;
		for (Object[] nose : NOSES) {
			BufferedImage img = golem();
			nose(img, ((Integer) nose[1]) / 360f, ((Double) nose[2]).floatValue(), ((Double) nose[3]).floatValue());
			ImageIO.write(img, "png", new File(entity, nose[0] + ".png"));
			if (base == null) {
				base = img;
			}
		}
		ImageIO.write(egg(), "png", new File(assets, "textures/item/farmer_golem_spawn_egg.png"));
		BufferedImage icon = icon(base);
		ImageIO.write(icon, "png", new File(assets, "icon.png"));
		if (args.length > 1) {
			ImageIO.write(scale(icon, 4), "png", new File(args[1], "icon-512.png"));
		}
	}

	/** Agrandit une image sans lissage : chaque pixel devient un carré de {@code factor} × {@code factor}. */
	static BufferedImage scale(BufferedImage in, int factor) {
		BufferedImage out = new BufferedImage(in.getWidth() * factor, in.getHeight() * factor, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < out.getHeight(); y++) {
			for (int x = 0; x < out.getWidth(); x++) {
				out.setRGB(x, y, in.getRGB(x / factor, y / factor));
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ golem

	static BufferedImage golem() {
		BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		Random r = new Random(1);
		// Tête : une botte de foin liée par deux ficelles qui passent par-dessus.
		box(img, r, 0, 0, 8, 5, 10);
		for (int col : new int[] {1, 6}) {
			for (int z = 0; z < 10; z++) {
				twine(img, r, 10 + col, z);      // dessus
				twine(img, r, 18 + col, z);      // dessous
			}
			for (int y = 0; y < 5; y++) {
				twine(img, r, 28 + col, 10 + y); // arrière
			}
		}
		// Visage : orbites (les yeux lumineux du golem de cuivre s'y superposent) et sourcils.
		for (int x : new int[] {11, 12, 15, 16}) {
			set(img, x, 12, EYE);
			set(img, x, 13, EYE);
			set(img, x, 11, STRAW[1]);
		}
		// Corps, avec une ceinture de ficelle.
		box(img, r, 0, 15, 8, 6, 6);
		for (int x = 0; x < 28; x++) {
			twine(img, r, x, 21 + 4);
		}
		// Bras, avec un lien au poignet.
		box(img, r, 36, 16, 3, 10, 4);
		box(img, r, 50, 16, 3, 10, 4);
		for (int x = 36; x < 64; x++) {
			twine(img, r, x, 20 + 7);
		}
		// Jambes.
		box(img, r, 0, 27, 4, 5, 4);
		box(img, r, 16, 27, 4, 5, 4);
		// Antenne : une brindille. La boule du golem de cuivre (4×4×4 en 37,0) reste transparente :
		// le mod plante à la place la culture de la spécialisation.
		boxFill(img, r, 37, 8, 2, 4, 2, TWIG);
		return img;
	}

	/** Une boîte au découpage standard de Minecraft, couverte de brins de paille. */
	static void box(BufferedImage img, Random r, int u, int v, int w, int h, int d) {
		face(img, r, u + d, v, w, d, false);              // dessus
		face(img, r, u + d + w, v, w, d, false);          // dessous
		face(img, r, u, v + d, d, h, true);               // côté
		face(img, r, u + d, v + d, w, h, true);           // devant
		face(img, r, u + d + w, v + d, d, h, true);       // autre côté
		face(img, r, u + 2 * d + w, v + d, w, h, true);   // arrière
		// Le dessous est un peu plus sombre.
		shade(img, u + d + w, v, w, d, -1);
	}

	/** Brins dans le sens de la hauteur (côtés) ou de la profondeur (dessus, dessous). */
	static void face(BufferedImage img, Random r, int x0, int y0, int w, int h, boolean vertical) {
		int strands = vertical ? w : h;
		int length = vertical ? h : w;
		for (int s = 0; s < strands; s++) {
			int shade = 2 + r.nextInt(4); // 2 à 5
			for (int t = 0; t < length; t++) {
				int c = shade;
				double roll = r.nextDouble();
				if (roll < 0.12) {
					c -= 1 + r.nextInt(2);   // nœud, brin cassé
				} else if (roll < 0.22) {
					c += 1;                  // reflet
				}
				if (r.nextDouble() < 0.15) {
					shade = Math.max(2, Math.min(5, shade + (r.nextBoolean() ? 1 : -1)));
				}
				int x = vertical ? x0 + s : x0 + t;
				int y = vertical ? y0 + t : y0 + s;
				if (vertical && t == length - 1) {
					c -= 1;                  // ombre en bas de chaque face
				}
				set(img, x, y, STRAW[Math.max(0, Math.min(STRAW.length - 1, c))]);
			}
		}
	}

	static void boxFill(BufferedImage img, Random r, int u, int v, int w, int h, int d, int[] palette) {
		int[][] faces = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}};
		for (int[] f : faces) {
			for (int y = f[1]; y < f[1] + f[3]; y++) {
				for (int x = f[0]; x < f[0] + f[2]; x++) {
					set(img, x, y, palette[r.nextInt(palette.length)]);
				}
			}
		}
	}

	/** Ficelle, seulement là où la texture est déjà peinte. */
	static void twine(BufferedImage img, Random r, int x, int y) {
		if ((img.getRGB(x, y) >>> 24) != 0) {
			set(img, x, y, TWINE[1 + r.nextInt(3)]);
		}
	}

	static void shade(BufferedImage img, int x0, int y0, int w, int h, int delta) {
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				int c = img.getRGB(x, y) & 0xffffff;
				for (int i = 0; i < STRAW.length; i++) {
					if (STRAW[i] == c) {
						set(img, x, y, STRAW[Math.max(0, Math.min(STRAW.length - 1, i + delta))]);
					}
				}
			}
		}
	}

	/** Le nez (boîte 2×3×2 en 56,0), dans la couleur de la spécialisation. */
	static void nose(BufferedImage img, float h, float s, float b) {
		int light = hsb(h, s * 0.9f, Math.min(1f, b + 0.12f));
		int mid = hsb(h, s, b);
		int dark = hsb(h, s, b * 0.78f);
		int darker = hsb(h, s, b * 0.6f);
		fill(img, 58, 0, 2, 2, light);   // dessus
		fill(img, 60, 0, 2, 2, darker);  // dessous
		fill(img, 56, 2, 2, 3, dark);    // côté
		fill(img, 58, 2, 2, 3, mid);     // devant
		fill(img, 60, 2, 2, 3, dark);    // autre côté
		fill(img, 62, 2, 2, 3, dark);    // arrière
		set(img, 58, 2, light);          // reflet
		set(img, 59, 4, dark);
		set(img, 58, 4, dark);
	}

	// ------------------------------------------------------------------ œuf et icône

	/** Un œuf de paille de 16×16, avec deux ficelles et une touche rouge au sommet. */
	static BufferedImage egg() {
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Random r = new Random(2);
		double cx = 7.5, cy = 8.5;
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double dy = (y - cy) / (y < cy ? 7.4 : 6.6);
				double dx = (x - cx) / (5.6 + (y - cy) * 0.12);
				double dist = dx * dx + dy * dy;
				if (dist > 1.0) {
					continue;
				}
				int c = 3 + r.nextInt(3);
				if (x < 6 && y < 8) c++;          // lumière en haut à gauche
				if (x > 9 || y > 12) c--;         // ombre en bas à droite
				if (dist > 0.72) c -= 2;          // contour
				set(img, x, y, STRAW[Math.max(0, Math.min(STRAW.length - 1, c))]);
			}
		}
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if ((img.getRGB(x, y) >>> 24) != 0 && (y == 6 || y == 11)) {
					set(img, x, y, TWINE[1 + r.nextInt(3)]);
				}
			}
		}
		set(img, 7, 2, hsb(0, 1f, 0.85f));
		set(img, 8, 2, hsb(0, 1f, 0.7f));
		return img;
	}

	/** L'icône : le golem vu de face, agrandi. */
	static BufferedImage icon(BufferedImage t) {
		int[][] view = new int[24][14];
		blit(view, t, 39, 10, 2, 4, 6, 4);   // brindille
		blit(view, t, 10, 10, 8, 5, 3, 8);   // visage
		blit(view, t, 6, 21, 8, 6, 3, 13);   // corps
		blit(view, t, 40, 20, 3, 10, 0, 13); // bras
		blit(view, t, 54, 20, 3, 10, 11, 13);
		blit(view, t, 4, 31, 4, 5, 3, 19);   // jambes
		blit(view, t, 20, 31, 4, 5, 7, 19);
		blit(view, t, 58, 2, 2, 3, 6, 11);   // nez
		// Un épi de blé au bout de la brindille, comme en jeu.
		String[] ear = {".a..", "aba.", ".aba", "aba.", ".a.."};
		for (int j = 0; j < ear.length; j++) {
			for (int i = 0; i < 4; i++) {
				char ch = ear[j].charAt(i);
				if (ch != '.') {
					view[j][5 + i] = 0xff000000 | (ch == 'a' ? STRAW[5] : STRAW[3]);
				}
			}
		}
		int glow = 0xffdd99;
		for (int x : new int[] {4, 5, 8, 9}) {
			view[10][x] = 0xff000000 | glow;
			view[11][x] = 0xff000000 | glow;
		}
		int scale = 5;
		BufferedImage img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
		int ox = (128 - 14 * scale) / 2, oy = (128 - 24 * scale) / 2;
		for (int y = 0; y < 24; y++) {
			for (int x = 0; x < 14; x++) {
				for (int py = 0; py < scale; py++) {
					for (int px = 0; px < scale; px++) {
						img.setRGB(ox + x * scale + px, oy + y * scale + py, view[y][x]);
					}
				}
			}
		}
		return img;
	}

	static void blit(int[][] view, BufferedImage t, int u, int v, int w, int h, int x, int y) {
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				view[y + j][x + i] = t.getRGB(u + i, v + j);
			}
		}
	}

	// ------------------------------------------------------------------ utilitaires

	static void set(BufferedImage img, int x, int y, int rgb) {
		img.setRGB(x, y, 0xff000000 | rgb);
	}

	static void fill(BufferedImage img, int x0, int y0, int w, int h, int rgb) {
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				set(img, x, y, rgb);
			}
		}
	}

	static int hsb(float h, float s, float b) {
		return Color.HSBtoRGB(h, s, b) & 0xffffff;
	}
}
