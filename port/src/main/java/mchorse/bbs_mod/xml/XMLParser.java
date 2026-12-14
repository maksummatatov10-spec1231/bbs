package mchorse.bbs_mod.xml;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

public class XMLParser
{
    public static void main(String[] test)
    {
        XMLRootNode parse = parse("<book>" +
                "<test re:property=\"hello\" twice=\"true\" looks='good'/>" +
                "<test re:property=\"hello\" twice=\"true\" looks='good'/>" +
                "<title>Aloha bitches!<br/></title>" +
                "<!-- This is a comment -->" +
                "</book>");

        System.out.println(parse);
    }

    public static XMLRootNode parse(String string)
    {
        XMLRootNode xmlRootNode = new XMLRootNode();
        Stack<XMLTagNode> stack = new Stack<>();

        int l = string.length();
        StringBuilder buffer = new StringBuilder();
        boolean tag = false;

        stack.add(xmlRootNode);

        for (int i = 0; i < l; i++)
        {
            char c = string.charAt(i);

            if (tag)
            {
                int index = string.indexOf('>', i);
                String tagString = string.substring(i, index);

                if (c == '/')
                {
                    String trimmed = tagString.substring(1).trim();

                    if (stack.peek().type.equals(trimmed))
                    {
                        stack.pop();
                    }
                    else
                    {
                        throw new XMLParserException("Unexpected closing tag with name \"" + trimmed + "\"!");
                    }
                }
                else if (tagString.startsWith("!--") && tagString.endsWith("--"))
                {
                    XMLCommentNode comment = new XMLCommentNode(tagString.substring(3, tagString.length() - 2));

                    stack.peek().add(comment);
                }
                else
                {
                    XMLTagNode tagParsed = parseTag(tagString);

                    stack.peek().add(tagParsed);

                    if (!tagParsed.isSelfContained())
                    {
                        stack.add(tagParsed);
                    }
                }

                i = index;
                tag = false;
            }
            else
            {
                if (c == '<')
                {
                    String text = buffer.toString().trim();

                    if (!text.isEmpty())
                    {
                        stack.peek().add(new XMLTextNode(text));
                    }

                    buffer = new StringBuilder();
                    tag = true;

                    continue;
                }

                buffer.append(c);
            }
        }

        return xmlRootNode;
    }

    private static XMLTagNode parseTag(String string)
    {
        List<String> terms = new ArrayList<>();
        Buffer builder = new Buffer();
        int l = string.length();
        char quote = 0;
        boolean selfContained = false;

        Runnable flush = () ->
        {
            String f = builder.flush();

            if (f != null)
            {
                terms.add(f);
            }
        };

        for (int i = 0; i < l; i++)
        {
            char c = string.charAt(i);
            boolean ws = Character.isWhitespace(c);

            if (i == l - 1 && c == '/')
            {
                selfContained = true;

                continue;
            }

            if (c == '=')
            {
                flush.run();
                terms.add("=");

                continue;
            }
            if (c == '"' || c == '\'')
            {
                if (quote == 0)
                {
                    flush.run();

                    quote = c;

                    continue;
                }
                else if (quote == c)
                {
                    flush.run();

                    quote = 0;

                    continue;
                }
            }

            if (ws && quote == 0)
            {
                flush.run();

                continue;
            }

            if (!ws && !isAllowedInName(c))
            {
                throw new XMLParserException("Prohibited character \"" + c + "\" in the tag terms!");
            }

            builder.getBuilder().append(c);
        }

        flush.run();

        if (terms.isEmpty())
        {
            throw new XMLParserException("Tag is empty!");
        }

        if ((terms.size() - 1) % 3 != 0)
        {
            throw new XMLParserException("Broken terms parsing: " + terms);
        }

        XMLTagNode node = new XMLTagNode(terms.get(0));

        for (int i = 1; i < terms.size(); i += 3)
        {
            String key = terms.get(i);
            String value = terms.get(i + 2);

            node.attributes.put(key, value);
        }

        if (selfContained)
        {
            node.markSelfContained();
        }

        return node;
    }

    private static boolean isAllowedInName(char character)
    {
        return Character.isAlphabetic(character) || Character.isDigit(character)
            || character == '_' || character == '-' || character == '.' || character == ':';
    }

    private static class Buffer
    {
        private StringBuilder builder = new StringBuilder();

        public String flush()
        {
            String string = this.builder.toString();

            this.builder = new StringBuilder();

            return string.isEmpty() ? null : string;
        }

        public StringBuilder getBuilder()
        {
            return this.builder;
        }
    }
}