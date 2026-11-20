package de.echowp.newsflash;
public class FetcherAccess { public static Article convert(Feed f, FeedParser.Item i, long now) { return Fetcher.toArticle(f, i, now); } }
