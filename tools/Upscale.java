import javax.imageio.ImageIO; import java.awt.image.BufferedImage; import java.io.File;
public class Upscale { public static void main(String[] a) throws Exception {
 BufferedImage in = ImageIO.read(new File(a[0])); int s = Integer.parseInt(a[2]);
 BufferedImage out = new BufferedImage(in.getWidth()*s, in.getHeight()*s, BufferedImage.TYPE_INT_ARGB);
 for (int y=0;y<out.getHeight();y++) for (int x=0;x<out.getWidth();x++){ int c=in.getRGB(x/s,y/s); if(((c>>>24)&0xff)==0) c=((x/8+y/8)%2==0)?0xffcccccc:0xffffffff; out.setRGB(x,y,c);} 
 ImageIO.write(out,"png",new File(a[1])); } }
