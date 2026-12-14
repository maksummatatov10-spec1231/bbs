package mchorse.bbs_mod.xml;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class XMLTagNode extends XMLNode
{
    public String type;
    public Map<String, String> attributes = new HashMap<>();

    protected List<XMLNode> children = new ArrayList<>();

    private boolean selfContained;

    public XMLTagNode(String type)
    {
        this.type = type;
    }

    public void add(XMLNode node)
    {
        node.parent = this;

        if (!this.children.contains(node))
        {
            this.children.add(node);
        }
    }

    public void remove(XMLNode node)
    {
        int i = this.children.indexOf(node);

        if (i >= 0)
        {
            this.children.remove(i);

            node.parent = null;
        }
    }

    public boolean isSelfContained()
    {
        return this.selfContained;
    }

    public void markSelfContained()
    {
        this.selfContained = true;
    }
}