class ArticleReference {
  const ArticleReference({required this.label, required this.url});

  final String label;
  final String url;
}

class Article {
  const Article({
    required this.id,
    required this.title,
    required this.summary,
    required this.content,
    required this.category,
    required this.authorName,
    required this.readTimeMinutes,
    required this.featured,
    required this.publishedDateLabel,
    required this.cover,
    required this.keyTakeaways,
    required this.references,
    this.remote = false,
  });

  final String id;
  final String title;
  final String summary;
  final String content;
  final String category;
  final String authorName;
  final int readTimeMinutes;
  final bool featured;
  final String publishedDateLabel;
  final String cover;
  final List<String> keyTakeaways;
  final List<ArticleReference> references;
  final bool remote;

  factory Article.fromJson(Map<String, dynamic> json, {bool remote = false}) {
    final references = (json['references'] as List<dynamic>? ?? const [])
        .whereType<Map<String, dynamic>>()
        .map(
          (item) => ArticleReference(
            label: item['label'] as String? ?? '',
            url: item['url'] as String? ?? '',
          ),
        )
        .toList(growable: false);
    return Article(
      id: json['id'] as String? ?? '',
      title: json['title'] as String? ?? '',
      summary: json['summary'] as String? ?? '',
      content: json['content'] as String? ?? '',
      category: json['category'] as String? ?? 'Technology',
      authorName: json['authorName'] as String? ?? 'CHENUX TECH',
      readTimeMinutes: (json['readTimeMinutes'] as num?)?.toInt() ?? 5,
      featured: json['featured'] as bool? ?? false,
      publishedDateLabel: json['publishedDateLabel'] as String? ?? '',
      cover: json['cover'] as String? ?? '',
      keyTakeaways: (json['keyTakeaways'] as List<dynamic>? ?? const [])
          .whereType<String>()
          .toList(growable: false),
      references: references,
      remote: remote,
    );
  }

  factory Article.fromFirestore(String id, Map<String, dynamic> data) =>
      Article.fromJson({...data, 'id': id}, remote: true);
}
