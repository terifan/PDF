package org.terifan.pdfwriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static org.testng.Assert.*;
import org.testng.annotations.Test;
import samples.TestSingleCenter;


public class SVGNGTest
{
	private static byte[] svg(String aBody)
	{
		return ("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"10 20 100 50\" width=\"200\" height=\"100\">" + aBody + "</svg>").getBytes(StandardCharsets.UTF_8);
	}


	@Test
	public void testLogoAndPDF() throws IOException
	{
		byte[] logo = TestSingleCenter.class.getResourceAsStream("meerkatferries_logo.svg").readAllBytes();
		SVG svg = new SVG(logo);
		ByteArrayOutputStream pdfBytes = new ByteArrayOutputStream();
		try (PDFWriter pdf = new PDFWriter(pdfBytes); Page page = pdf.addPage())
		{
			svg.layout(25, 175);
			assertEquals(svg.getLayoutWidth(), 150, 0.00001);
			assertEquals(svg.getLayoutHeight(), 158.025, 0.00001);
			Output output = new Output();
			assertEquals(svg.produce(pdf, output, page, 300, 25, 0, 175), 141.975, 0.00001);
			String rendered = output.toString();
			assertTrue(rendered.contains("0.03529411764705882 0.27450980392156865 0.39215686274509803 rg"));
			assertEquals(rendered.split("\nf\\*?\n", -1).length - 1, 19);
			assertTrue(rendered.contains("\nf*\n"));
			assertTrue(svg.isConsumed());
			assertEquals(svg.produce(pdf, new Output(), page, 300, 25, 0, 175), 300, 0.00001);
			svg.reuseContent();
			page.append(new ContentArea(25, 300, 175, 0, new ContentStream().add(svg)));
		}
		assertTrue(new String(pdfBytes.toByteArray(), StandardCharsets.ISO_8859_1).startsWith("%PDF-"));
	}


	@Test
	public void testCoordinatesAndInheritedFill() throws IOException
	{
		SVG svg = new SVG(svg("<g fill=\"#f00\" fill-rule=\"evenodd\"><path d=\"M10 20 20 20 l5-5 h5 v10 c1 2 3 4 5 6 s2 3 4 5 q3 3 6 0 t6 0 z m1 2 l3 4\"/></g>"), 200, 200);
		svg.layout(0, 200);
		Output output = new Output();
		assertEquals(svg.produce(null, output, null, 300, 30, 0, 230), 100, 0.00001);
		String rendered = output.toString();
		assertTrue(rendered.contains("30 100 200 200 re W n\n2 0 0 -2 10 290 cm\n"));
		assertTrue(rendered.contains("1 0 0 rg\n10 20 m\n20 20 l\n25 15 l\n30 15 l\n30 25 l\n"));
		assertTrue(rendered.contains("31 27 33 29 35 31 c\n37 33 37 34 39 36 c\n41 38 43 38 45 36 c\n47 34 49 34 51 36 c\n"));
		assertTrue(rendered.contains("11 22 m\n14 26 l\nf*\n"));
	}


	@Test
	public void testSmallNumbersRemainValidPDFNumbers() throws IOException
	{
		SVG svg = new SVG(svg("<path d=\"M1e-8 0 L2e-8 1 Z\"/>"), 0.00001, 0.00001);
		Output output = new Output();
		svg.produce(null, output, null, 1, 0, 0, 1);
		assertTrue(output.toString().contains("0.00000001 0 m\n0.00000002 1 l"));
		Matcher matrix = Pattern.compile("(?m)^([0-9.]+) 0 0 -([0-9.]+) [0-9.-]+ [0-9.-]+ cm$").matcher(output.toString());
		assertTrue(matrix.find());
		assertEquals(Double.parseDouble(matrix.group(1)), 0.0000001, 1e-18);
		assertEquals(Double.parseDouble(matrix.group(2)), 0.0000001, 1e-18);
	}


	@Test
	public void testMalformedAndUnsupportedSVG()
	{
		assertThrows(IllegalArgumentException.class, () -> new SVG(svg("<path d=\"M0 0 L1\"/>")));
		assertThrows(IllegalArgumentException.class, () -> new SVG(svg("<path d=\"M0 0 A1 1 0 0 0 2 2\"/>")));
		assertThrows(IllegalArgumentException.class, () -> new SVG(svg("<path stroke=\"red\" d=\"M0 0\"/>")));
		assertThrows(IllegalArgumentException.class, () -> new SVG(svg("<circle r=\"4\"/>")));
		assertThrows(IllegalArgumentException.class, () -> new SVG("<!DOCTYPE svg [<!ENTITY x SYSTEM \"file:///does-not-exist\">]><svg>&x;</svg>".getBytes(StandardCharsets.UTF_8)));
	}
}
