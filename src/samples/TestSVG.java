package samples;

import java.io.FileOutputStream;
import java.util.Arrays;
import org.terifan.pdfwriter.Anchor;
import org.terifan.pdfwriter.ContentArea;
import org.terifan.pdfwriter.ContentStream;
import org.terifan.pdfwriter.PDFWriter;
import org.terifan.pdfwriter.Page;
import org.terifan.pdfwriter.SVG;


public class TestSVG
{
	public static void main(String... args)
	{
		try
		{
			try (PDFWriter pdf = new PDFWriter(new FileOutputStream("c:\\temp\\output.pdf")))
			{
				try (Page page = pdf.addPage())
				{
					int w = page.getDimension().width;
					int h = page.getDimension().height;

					for (Anchor a : Arrays.asList(Anchor.NORTH_WEST, Anchor.CENTER, Anchor.SOUTH_EAST))
					{
						SVG svg1 = new SVG(TestSVG.class.getResourceAsStream("resources/meerkatferries_logo.svg").readAllBytes()).setAnchor(a);
						page.append(new ContentArea(0, h, w, 0, new ContentStream().add(svg1)).setAnchor(Anchor.NORTH_WEST));

						SVG svg2 = new SVG(TestSVG.class.getResourceAsStream("resources/pof_logo.svg").readAllBytes(), 200, 80).setAnchor(a);
						page.append(new ContentArea(0, h, w, 0, new ContentStream().add(svg2)).setAnchor(Anchor.CENTER));

						SVG svg3 = new SVG(TestSVG.class.getResourceAsStream("resources/gncl_logo.svg").readAllBytes(), 200, 100).setAnchor(a);
						page.append(new ContentArea(0, h, w, 0, new ContentStream().add(svg3)).setAnchor(Anchor.SOUTH_EAST));
					}
				}
			}
		}
		catch (Throwable e)
		{
			e.printStackTrace(System.out);
		}
	}
}
