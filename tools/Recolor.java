import javax.imageio.ImageIO; import java.awt.Color; import java.awt.image.BufferedImage; import java.io.File;
/** Recolore la texture du golem de cuivre en tons paille/foin. Usage : Recolor in.png out.png [nez:x0,y0,x1,y1 [teinte du nez en degrés, 0 = rouge [clair|fonce]]] */
public class Recolor { public static void main(String[] a) throws Exception {
 BufferedImage in = ImageIO.read(new File(a[0]));
 BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
 int[] red = a.length > 2 ? java.util.Arrays.stream(a[2].split(",")).mapToInt(Integer::parseInt).toArray() : null;
 float noseHue = a.length > 3 ? Integer.parseInt(a[3]) / 360f : 0f;
 boolean light = a.length > 4 && a[4].equals("clair"); // nez éclairci et moins saturé
 boolean dark = a.length > 4 && a[4].equals("fonce");  // nez assombri et moins saturé (brun)
 for (int y=0;y<in.getHeight();y++) for (int x=0;x<in.getWidth();x++){
  int c=in.getRGB(x,y); int alpha=(c>>>24)&0xff;
  if(alpha==0){out.setRGB(x,y,0);continue;}
  float[] hsb=Color.RGBtoHSB((c>>16)&0xff,(c>>8)&0xff,c&0xff,null);
  boolean redstone = red!=null && x>=red[0] && y>=red[1] && x<=red[2] && y<=red[3];
  float h = redstone ? noseHue : 0.125f;
  float s = redstone ? (light ? 0.6f : dark ? 0.7f : Math.min(1f, hsb[1]*1.6f+0.2f)) : Math.min(1f, hsb[1]*1.05f);
  float b = redstone ? (light ? Math.min(1f, hsb[2]*1.1f+0.1f) : dark ? hsb[2]*0.6f : hsb[2]*0.95f) : Math.min(1f, hsb[2]*1.08f+0.02f);
  int rgb=Color.HSBtoRGB(h,s,b)&0xffffff; out.setRGB(x,y,(alpha<<24)|rgb);}
 ImageIO.write(out,"png",new File(a[1])); } }
