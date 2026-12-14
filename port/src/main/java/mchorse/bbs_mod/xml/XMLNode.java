package mchorse.bbs_mod.xml;

public class XMLNode
{
    protected XMLTagNode parent;

    public XMLTagNode getParent()
    {
        return this.parent;
    }

    public void removeFromParent()
    {
        if (this.parent != null)
        {
            this.parent.remove(this);
        }
    }

    public boolean isRoot()
    {
        return this instanceof XMLRootNode;
    }

    public boolean isTag()
    {
        return this.getClass() == XMLTagNode.class;
    }

    public boolean isText()
    {
        return this instanceof XMLTextNode;
    }
}