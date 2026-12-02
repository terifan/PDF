package org.terifan.pdfwriter;


class KEY
{
	private final long id;
	private static volatile long counter;


	public KEY()
	{
		id = ++counter;
	}


	@Override
	public String toString()
	{
		return "#" + id;
	}


	@Override
	public int hashCode()
	{
		int hash = 5;
		hash = 97 * hash + (int)(this.id ^ (this.id >>> 32));
		return hash;
	}


	@Override
	public boolean equals(Object obj)
	{
		if (this == obj)
		{
			return true;
		}
		if (obj == null)
		{
			return false;
		}
		if (getClass() != obj.getClass())
		{
			return false;
		}
		final KEY other = (KEY)obj;
		return this.id == other.id;
	}
}
