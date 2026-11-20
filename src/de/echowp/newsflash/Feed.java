package de.echowp.newsflash;

/** Eine Nachrichtenquelle (RSS/Atom-Feed). */
public class Feed {
    public String url, source, name, region, topic, status;
    public boolean enabled = true, custom;
    public long lastOk;

    public Feed() {}

    public Feed(String source, String section, String url, String region, String topic) {
        this.source = source;
        this.name = section == null ? source : source + " – " + section;
        this.url = url;
        this.region = region;
        this.topic = topic;
    }
}
