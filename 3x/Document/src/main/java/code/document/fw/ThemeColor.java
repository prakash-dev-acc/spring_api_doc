package code.document.fw;

/**
 * @author Prakasha.prusty
 * 02-Mar-2026
 */
public enum ThemeColor
{
    BLUE, VIOLET, TEAL, INDIGO, EMERALD, ROSE, CYAN, AMBER_GOLD, JADE_GREEN, BURNT_ORANGE, TANGERINE;

    public String toCssValue()
    {
        return name().toLowerCase();
    }
}
