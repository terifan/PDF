package org.terifan.pdfwriter;

import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;


/**
 * Vector SVG content supporting paths and groups, hexadecimal, black, white
 * or none fills, inherited fill rules, viewBox, and M/L/H/V/C/S/Q/T/Z path
 * commands. SVG pixels are treated as PDF points. Dimensions default to the
 * SVG width and height, or the corresponding viewBox dimensions when absent.
 * Layout scales the viewport down to fit the available width, without enlarging
 * it. The viewBox is positioned within the viewport using the SVG anchor,
 * centered by default, with its aspect ratio preserved. This anchor is
 * independent of the content area's anchor. Unsupported SVG features are
 * rejected.
 */
public class SVG implements Content
{
	private static final String SVG_NS = "http://www.w3.org/2000/svg";
	private static final Pattern NUMBER = Pattern.compile("[+-]?(?:(?:\\d+\\.?\\d*)|(?:\\.\\d+))(?:[eE][+-]?\\d+)?");
	private final ArrayList<Shape> mShapes = new ArrayList<>();
	private double mViewX, mViewY, mViewWidth, mViewHeight;
	private double mWidth, mHeight, mLayoutWidth, mLayoutHeight;
	private Anchor mAnchor = Anchor.CENTER;
	private boolean mConsumed;


	public SVG(byte[] aContent)
	{
		parse(aContent);
		mLayoutWidth = mWidth;
		mLayoutHeight = mHeight;
	}


	/**
	 * Overrides the SVG viewport size in PDF points.
	 */
	public SVG(byte[] aContent, double aWidth, double aHeight)
	{
		this(aContent);
		if (!Double.isFinite(aWidth) || !Double.isFinite(aHeight) || aWidth <= 0 || aHeight <= 0)
		{
			throw new IllegalArgumentException("SVG dimensions must be positive finite numbers");
		}
		mWidth = mLayoutWidth = aWidth;
		mHeight = mLayoutHeight = aHeight;
	}


	public Anchor getAnchor()
	{
		return mAnchor;
	}


	/**
	 * Sets the position of the aspect-ratio-preserved viewBox within the SVG
	 * viewport. The default is {@link Anchor#CENTER}.
	 */
	public SVG setAnchor(Anchor aAnchor)
	{
		mAnchor = Objects.requireNonNull(aAnchor, "anchor");
		return this;
	}


	private void parse(byte[] aContent)
	{
		try
		{
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
			factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
			factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
			factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
			var builder = factory.newDocumentBuilder();
			builder.setErrorHandler(new DefaultHandler()
			{
				@Override
				public void error(SAXParseException aException) throws SAXException { throw aException; }

				@Override
				public void fatalError(SAXParseException aException) throws SAXException { throw aException; }
			});
			Element root = builder.parse(new ByteArrayInputStream(aContent)).getDocumentElement();
			if (!"svg".equals(root.getLocalName()) || !(SVG_NS.equals(root.getNamespaceURI()) || root.getNamespaceURI() == null))
			{
				throw new IllegalArgumentException("Expected an SVG root element");
			}
			checkAttributes(root, "viewBox", "width", "height", "preserveAspectRatio", "fill", "fill-rule");
			String viewBox = root.getAttribute("viewBox").trim();
			double[] view = viewBox.isEmpty() ? null : numbers(viewBox);
			if (view != null && (view.length != 4 || view[2] <= 0 || view[3] <= 0))
			{
				throw new IllegalArgumentException("Invalid SVG viewBox");
			}
			mWidth = dimension(root.getAttribute("width"), view == null ? 0 : view[2]);
			mHeight = dimension(root.getAttribute("height"), view == null ? 0 : view[3]);
			if (mWidth <= 0 || mHeight <= 0)
			{
				throw new IllegalArgumentException("SVG requires positive width and height or a viewBox");
			}
			mViewX = view == null ? 0 : view[0];
			mViewY = view == null ? 0 : view[1];
			mViewWidth = view == null ? mWidth : view[2];
			mViewHeight = view == null ? mHeight : view[3];
			String aspect = root.getAttribute("preserveAspectRatio").trim();
			if (!aspect.isEmpty() && !aspect.equals("xMidYMid") && !aspect.equals("xMidYMid meet"))
			{
				throw new IllegalArgumentException("Unsupported preserveAspectRatio: " + aspect);
			}
			readChildren(root, fill(root, "#000000"), rule(root, false));
		}
		catch (ParserConfigurationException | SAXException | IOException e)
		{
			throw new IllegalArgumentException("Invalid SVG XML", e);
		}
	}


	private static double dimension(String aValue, double aDefault)
	{
		if (aValue.isEmpty())
		{
			return aDefault;
		}
		String value = aValue.trim();
		if (value.endsWith("px"))
		{
			value = value.substring(0, value.length() - 2);
		}
		double[] values = numbers(value);
		if (values.length != 1 || values[0] <= 0)
		{
			throw new IllegalArgumentException("Invalid SVG dimension: " + aValue);
		}
		return values[0];
	}


	private static void checkAttributes(Element aElement, String... aAllowed)
	{
		NamedNodeMap attributes = aElement.getAttributes();
		for (int i = 0; i < attributes.getLength(); i++)
		{
			Node attr = attributes.item(i);
			String name = attr.getNodeName();
			if (name.equals("xmlns") || name.startsWith("xmlns:") || name.equals("id"))
			{
				continue;
			}
			boolean allowed = false;
			for (String candidate : aAllowed)
			{
				allowed |= name.equals(candidate);
			}
			if (!allowed)
			{
				throw new IllegalArgumentException("Unsupported SVG attribute: " + name);
			}
		}
	}


	private void readChildren(Element aParent, String aFill, boolean aEvenOdd)
	{
		for (Node node = aParent.getFirstChild(); node != null; node = node.getNextSibling())
		{
			if (!(node instanceof Element element))
			{
				continue;
			}
			if (!(SVG_NS.equals(element.getNamespaceURI()) || element.getNamespaceURI() == null))
			{
				throw new IllegalArgumentException("Unsupported SVG namespace: " + element.getNamespaceURI());
			}
			switch (element.getLocalName())
			{
				case "g":
					checkAttributes(element, "fill", "fill-rule");
					readChildren(element, fill(element, aFill), rule(element, aEvenOdd));
					break;
				case "path":
					checkAttributes(element, "d", "fill", "fill-rule");
					if (!element.hasAttribute("d"))
					{
						throw new IllegalArgumentException("SVG path is missing d");
					}
					for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling())
					{
						if (child instanceof Element)
						{
							throw new IllegalArgumentException("Unsupported SVG path child: " + child.getNodeName());
						}
					}
					mShapes.add(new Shape(parsePath(element.getAttribute("d")), fill(element, aFill), rule(element, aEvenOdd)));
					break;
				case "title":
				case "desc":
					break;
				default:
					throw new IllegalArgumentException("Unsupported SVG element: " + element.getTagName());
			}
		}
	}


	private static String fill(Element aElement, String aInherited)
	{
		String value = aElement.hasAttribute("fill") ? aElement.getAttribute("fill").trim().toLowerCase(Locale.ROOT) : aInherited;
		if (value.equals("none"))
		{
			return value;
		}
		if (value.equals("black"))
		{
			return "#000000";
		}
		if (value.equals("white"))
		{
			return "#ffffff";
		}
		if (value.matches("#[0-9a-f]{3}"))
		{
			return "#" + value.charAt(1) + value.charAt(1) + value.charAt(2) + value.charAt(2) + value.charAt(3) + value.charAt(3);
		}
		if (!value.matches("#[0-9a-f]{6}"))
		{
			throw new IllegalArgumentException("Unsupported SVG fill: " + value);
		}
		return value;
	}


	private static boolean rule(Element aElement, boolean aInherited)
	{
		if (!aElement.hasAttribute("fill-rule"))
		{
			return aInherited;
		}
		String value = aElement.getAttribute("fill-rule").trim();
		if (!value.equals("nonzero") && !value.equals("evenodd"))
		{
			throw new IllegalArgumentException("Unsupported SVG fill-rule: " + value);
		}
		return value.equals("evenodd");
	}


	private static double[] numbers(String aText)
	{
		ArrayList<Double> values = new ArrayList<>();
		int pos = 0;
		while (pos < aText.length())
		{
			char c = aText.charAt(pos);
			if (Character.isWhitespace(c) || c == ',')
			{
				pos++;
				continue;
			}
			Matcher matcher = NUMBER.matcher(aText);
			matcher.region(pos, aText.length());
			if (!matcher.lookingAt())
			{
				throw new IllegalArgumentException("Invalid SVG number at: " + aText.substring(pos));
			}
			double value = Double.parseDouble(matcher.group());
			if (!Double.isFinite(value))
			{
				throw new IllegalArgumentException("Non-finite SVG number");
			}
			values.add(value);
			pos = matcher.end();
		}
		return values.stream().mapToDouble(Double::doubleValue).toArray();
	}


	private static Path2D.Double parsePath(String aData)
	{
		Path2D.Double path = new Path2D.Double();
		int pos = 0;
		char command = 0, previous = 0;
		double x = 0, y = 0, startX = 0, startY = 0, controlX = 0, controlY = 0;
		while (true)
		{
			while (pos < aData.length() && (Character.isWhitespace(aData.charAt(pos)) || aData.charAt(pos) == ',')) pos++;
			if (pos == aData.length()) break;
			char c = aData.charAt(pos);
			if (Character.isLetter(c))
			{
				command = c;
				pos++;
				if ("Zz".indexOf(command) >= 0)
				{
					if (previous == 0) throw new IllegalArgumentException("SVG path must start with moveto");
					path.closePath();
					x = startX;
					y = startY;
					previous = command;
					command = 0;
					continue;
				}
			}
			if (command == 0 || (previous == 0 && command != 'M' && command != 'm'))
			{
				throw new IllegalArgumentException("SVG path must start with moveto");
			}
			char upper = Character.toUpperCase(command);
			int count;
			switch (upper)
			{
				case 'M': case 'L': case 'T': count = 2; break;
				case 'H': case 'V': count = 1; break;
				case 'C': count = 6; break;
				case 'S': case 'Q': count = 4; break;
				default: throw new IllegalArgumentException("Unsupported SVG path command: " + command);
			}
			double[] v = new double[count];
			for (int i = 0; i < count; i++)
			{
				while (pos < aData.length() && (Character.isWhitespace(aData.charAt(pos)) || aData.charAt(pos) == ',')) pos++;
				Matcher matcher = NUMBER.matcher(aData);
				matcher.region(pos, aData.length());
				if (!matcher.lookingAt()) throw new IllegalArgumentException("Missing SVG path coordinate at position " + pos);
				v[i] = Double.parseDouble(matcher.group());
				if (!Double.isFinite(v[i])) throw new IllegalArgumentException("Non-finite SVG path coordinate");
				pos = matcher.end();
			}
			boolean relative = Character.isLowerCase(command);
			double ox = relative ? x : 0, oy = relative ? y : 0;
			switch (upper)
			{
				case 'M':
					x = v[0] + ox; y = v[1] + oy;
					path.moveTo(x, y); startX = x; startY = y;
					command = relative ? 'l' : 'L';
					break;
				case 'L':
					x = v[0] + ox; y = v[1] + oy; path.lineTo(x, y); break;
				case 'H':
					x = v[0] + ox; path.lineTo(x, y); break;
				case 'V':
					y = v[0] + oy; path.lineTo(x, y); break;
				case 'C':
					path.curveTo(v[0] + ox, v[1] + oy, v[2] + ox, v[3] + oy, v[4] + ox, v[5] + oy);
					controlX = v[2] + ox; controlY = v[3] + oy; x = v[4] + ox; y = v[5] + oy; break;
				case 'S':
					double cx = "CcSs".indexOf(previous) >= 0 ? 2 * x - controlX : x;
					double cy = "CcSs".indexOf(previous) >= 0 ? 2 * y - controlY : y;
					path.curveTo(cx, cy, v[0] + ox, v[1] + oy, v[2] + ox, v[3] + oy);
					controlX = v[0] + ox; controlY = v[1] + oy; x = v[2] + ox; y = v[3] + oy; break;
				case 'Q':
					controlX = v[0] + ox; controlY = v[1] + oy; x = v[2] + ox; y = v[3] + oy;
					path.quadTo(controlX, controlY, x, y); break;
				case 'T':
					controlX = "QqTt".indexOf(previous) >= 0 ? 2 * x - controlX : x;
					controlY = "QqTt".indexOf(previous) >= 0 ? 2 * y - controlY : y;
					x = v[0] + ox; y = v[1] + oy; path.quadTo(controlX, controlY, x, y); break;
			}
			previous = upper == 'M' ? (relative ? 'm' : 'M') : command;
		}
		return path;
	}


	@Override
	public double produce(PDFWriter aPDFWriter, Output aOutput, Page aPage, double aBoundsTop, double aBoundsLeft, double aBoundsBottom, double aBoundsRight) throws IOException
	{
		if (mConsumed || mLayoutWidth == 0)
		{
			return aBoundsTop;
		}
		double scale = Math.min(mLayoutWidth / mViewWidth, mLayoutHeight / mViewHeight);
		double horizontalSpace = mLayoutWidth - scale * mViewWidth;
		double verticalSpace = mLayoutHeight - scale * mViewHeight;
		double left = aBoundsLeft;
		double top = aBoundsTop;
		switch (mAnchor)
		{
			case NORTH:
			case CENTER:
			case SOUTH:
				left += horizontalSpace / 2;
				break;
			case NORTH_EAST:
			case EAST:
			case SOUTH_EAST:
				left += horizontalSpace;
				break;
		}
		switch (mAnchor)
		{
			case WEST:
			case CENTER:
			case EAST:
				top -= verticalSpace / 2;
				break;
			case SOUTH_WEST:
			case SOUTH:
			case SOUTH_EAST:
				top -= verticalSpace;
				break;
		}
		aOutput.println("q");
		writeNumbers(aOutput, "re W n", aBoundsLeft, aBoundsTop - mLayoutHeight, mLayoutWidth, mLayoutHeight);
		writeNumbers(aOutput, "cm", scale, 0, 0, -scale, left - scale * mViewX, top + scale * mViewY);
		for (Shape shape : mShapes)
		{
			if (shape.fill.equals("none")) continue;
			int rgb = Integer.parseInt(shape.fill.substring(1), 16);
			writeNumbers(aOutput, "rg", ((rgb >> 16) & 255) / 255.0, ((rgb >> 8) & 255) / 255.0, (rgb & 255) / 255.0);
			PathIterator iterator = shape.path.getPathIterator(null);
			double[] v = new double[6];
			double x = 0, y = 0, sx = 0, sy = 0;
			while (!iterator.isDone())
			{
				switch (iterator.currentSegment(v))
				{
					case PathIterator.SEG_MOVETO:
						x = sx = v[0]; y = sy = v[1]; writeNumbers(aOutput, "m", x, y); break;
					case PathIterator.SEG_LINETO:
						x = v[0]; y = v[1]; writeNumbers(aOutput, "l", x, y); break;
					case PathIterator.SEG_CUBICTO:
						writeNumbers(aOutput, "c", v[0], v[1], v[2], v[3], v[4], v[5]);
						x = v[4]; y = v[5]; break;
					case PathIterator.SEG_QUADTO:
						writeNumbers(aOutput, "c", x + (v[0] - x) * 2 / 3, y + (v[1] - y) * 2 / 3,
							v[2] + (v[0] - v[2]) * 2 / 3, v[3] + (v[1] - v[3]) * 2 / 3, v[2], v[3]);
						x = v[2]; y = v[3]; break;
					case PathIterator.SEG_CLOSE:
						aOutput.println("h"); x = sx; y = sy; break;
				}
				iterator.next();
			}
			aOutput.println(shape.evenOdd ? "f*" : "f");
		}
		aOutput.println("Q");
		mConsumed = true;
		return aBoundsTop - mLayoutHeight;
	}


	private static void writeNumbers(Output aOutput, String aOperator, double... aNumbers) throws IOException
	{
		StringBuilder line = new StringBuilder();
		for (double number : aNumbers)
		{
			line.append(BigDecimal.valueOf(number).stripTrailingZeros().toPlainString()).append(' ');
		}
		aOutput.println(line.append(aOperator).toString());
	}


	@Override
	public void layout(double aBoundsLeft, double aBoundsRight)
	{
		double scale = Math.min(1, Math.max(0, aBoundsRight - aBoundsLeft) / mWidth);
		mLayoutWidth = mWidth * scale;
		mLayoutHeight = mHeight * scale;
	}


	@Override
	public double getLayoutWidth() { return mLayoutWidth; }

	@Override
	public double getLayoutHeight() { return mLayoutHeight; }

	@Override
	public void reuseContent() { mConsumed = false; }

	@Override
	public boolean isConsumed() { return mConsumed; }


	private static class Shape
	{
		final Path2D.Double path;
		final String fill;
		final boolean evenOdd;

		Shape(Path2D.Double aPath, String aFill, boolean aEvenOdd)
		{
			path = aPath;
			fill = aFill;
			evenOdd = aEvenOdd;
		}
	}
}
