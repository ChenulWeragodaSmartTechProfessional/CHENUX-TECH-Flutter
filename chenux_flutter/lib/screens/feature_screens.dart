import 'dart:async';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_ai/firebase_ai.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_markdown/flutter_markdown.dart';
import 'package:url_launcher/url_launcher.dart';

import '../models/article.dart';
import '../services/firebase_services.dart';
import 'home_screen.dart';

class NewsTab extends StatefulWidget {
  const NewsTab({
    super.key,
    required this.user,
    required this.articles,
    required this.language,
  });

  final User? user;
  final Future<List<Article>> articles;
  final String language;

  @override
  State<NewsTab> createState() => _NewsTabState();
}

class _NewsTabState extends State<NewsTab> {
  String _category = 'All';
  String _query = '';

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<List<Article>>(
      future: widget.articles,
      builder: (context, snapshot) {
        if (snapshot.hasError) {
          return Center(child: Text('Article load failed: ${snapshot.error}'));
        }
        if (!snapshot.hasData) {
          return const Center(child: CircularProgressIndicator());
        }
        final all = snapshot.data!;
        final categories = ['All', ...all.map((item) => item.category).toSet()];
        final filtered = all.where((article) {
          final matchesCategory =
              _category == 'All' || article.category == _category;
          final lower = _query.toLowerCase();
          return matchesCategory &&
              (lower.isEmpty ||
                  article.title.toLowerCase().contains(lower) ||
                  article.summary.toLowerCase().contains(lower));
        }).toList();
        return ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(
              'Tech News',
              style: Theme.of(context).textTheme.headlineMedium,
            ),
            const SizedBox(height: 8),
            TextField(
              onChanged: (value) => setState(() => _query = value.trim()),
              decoration: const InputDecoration(
                hintText: 'Search articles',
                prefixIcon: Icon(Icons.search),
              ),
            ),
            const SizedBox(height: 10),
            SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              child: Row(
                children: categories
                    .map(
                      (category) => Padding(
                        padding: const EdgeInsets.only(right: 8),
                        child: FilterChip(
                          label: Text(category),
                          selected: _category == category,
                          onSelected: (_) =>
                              setState(() => _category = category),
                        ),
                      ),
                    )
                    .toList(),
              ),
            ),
            const SizedBox(height: 8),
            if (filtered.isEmpty)
              const Padding(
                padding: EdgeInsets.all(32),
                child: Text('No published articles match this filter.'),
              ),
            ...filtered.map(
              (article) => ArticleCard(
                article: article,
                onTap: () => Navigator.of(context).push(
                  MaterialPageRoute<void>(
                    builder: (_) => ArticlePage(
                      article: article,
                      user: widget.user,
                      language: widget.language,
                    ),
                  ),
                ),
              ),
            ),
          ],
        );
      },
    );
  }
}

class ArticlePage extends StatelessWidget {
  const ArticlePage({
    super.key,
    required this.article,
    required this.user,
    required this.language,
  });

  final Article article;
  final User? user;
  final String language;

  Future<void> _toggleBookmark(BuildContext context) async {
    if (user == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Sign in to sync your saved articles.')),
      );
      return;
    }
    try {
      await ChenuxServices.toggleBookmark(
        user: user!,
        id: article.id,
        type: 'article',
        title: article.title,
        subtitle: article.category,
      );
    } on FirebaseException catch (error) {
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Could not update bookmark: ${error.message}'),
          ),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final textStyle = theme.textTheme.bodyLarge?.copyWith(
      color: theme.colorScheme.onSurface,
      height: 1.65,
    );
    return Scaffold(
      appBar: AppBar(
        title: const Text('CHENUX News'),
        actions: [
          IconButton(
            tooltip: 'Save article',
            onPressed: () => _toggleBookmark(context),
            icon: const Icon(Icons.bookmark_add_outlined),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(18, 8, 18, 32),
        children: [
          if (article.cover.isNotEmpty)
            ClipRRect(
              borderRadius: BorderRadius.circular(18),
              child: Image.asset(
                'assets/images/${article.cover}',
                height: 210,
                fit: BoxFit.cover,
              ),
            ),
          const SizedBox(height: 18),
          Text(
            '${article.category}  •  ${article.readTimeMinutes} min read',
            style: TextStyle(color: theme.colorScheme.primary),
          ),
          const SizedBox(height: 10),
          Text(article.title, style: theme.textTheme.headlineSmall),
          const SizedBox(height: 10),
          Text(
            '${article.authorName}  •  ${article.publishedDateLabel}',
            style: TextStyle(color: theme.colorScheme.onSurfaceVariant),
          ),
          const SizedBox(height: 18),
          MarkdownBody(
            data: article.content,
            selectable: true,
            styleSheet: MarkdownStyleSheet(
              a: TextStyle(color: theme.colorScheme.primary),
              p: textStyle,
              h1: theme.textTheme.headlineMedium?.copyWith(
                color: theme.colorScheme.onSurface,
              ),
              h2: theme.textTheme.titleLarge?.copyWith(
                color: theme.colorScheme.onSurface,
              ),
              code: theme.textTheme.bodyMedium?.copyWith(
                color: theme.colorScheme.primary,
                fontFamily: 'JetBrainsMono',
              ),
            ),
          ),
          if (article.keyTakeaways.isNotEmpty) ...[
            const SizedBox(height: 18),
            Text('Key takeaways', style: theme.textTheme.titleLarge),
            ...article.keyTakeaways.map(
              (item) => ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.check_circle_outline),
                title: Text(item),
              ),
            ),
          ],
          if (article.references.isNotEmpty) ...[
            const SizedBox(height: 12),
            Text('Sources', style: theme.textTheme.titleLarge),
            ...article.references.map(
              (item) => ListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(item.label),
                trailing: const Icon(Icons.open_in_new),
                onTap: () async {
                  final uri = Uri.tryParse(item.url);
                  if (uri == null || !await launchUrl(uri)) {
                    if (context.mounted) {
                      ScaffoldMessenger.of(context).showSnackBar(
                        const SnackBar(content: Text('Could not open source.')),
                      );
                    }
                  }
                },
              ),
            ),
          ],
        ],
      ),
    );
  }
}

class AiTab extends StatefulWidget {
  const AiTab({super.key, required this.user, required this.language});

  final User? user;
  final String language;

  @override
  State<AiTab> createState() => _AiTabState();
}

class _AiTabState extends State<AiTab> {
  final _input = TextEditingController();
  final _scroll = ScrollController();
  final List<_ChatLine> _lines = [];
  String? _threadId;
  bool _busy = false;
  bool _loaded = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    if (widget.user != null) unawaited(_restoreChat());
  }

  @override
  void dispose() {
    _input.dispose();
    _scroll.dispose();
    super.dispose();
  }

  Future<void> _restoreChat() async {
    try {
      final chats = await ChenuxServices.firestore
          .collection('users')
          .doc(widget.user!.uid)
          .collection('chats')
          .orderBy('updatedAt', descending: true)
          .limit(1)
          .get();
      if (chats.docs.isNotEmpty) {
        final thread = chats.docs.first;
        final messages = await thread.reference
            .collection('messages')
            .orderBy('createdAt')
            .limit(100)
            .get();
        if (!mounted) return;
        setState(() {
          _threadId = thread.id;
          _lines.addAll(
            messages.docs.map(
              (doc) => _ChatLine(
                text: doc.data()['text'] as String? ?? '',
                isModel: doc.data()['senderRole'] == 'model',
              ),
            ),
          );
        });
      }
    } on FirebaseException catch (error) {
      if (mounted) {
        setState(() => _error = 'Chat history unavailable: ${error.message}');
      }
    } finally {
      if (mounted) setState(() => _loaded = true);
    }
  }

  Future<void> _newChat() async {
    if (_busy) return;
    setState(() {
      _threadId = null;
      _lines.clear();
      _error = null;
    });
  }

  Future<void> _send() async {
    final prompt = _input.text.trim();
    if (prompt.isEmpty || _busy) return;
    _input.clear();
    final history = _lines
        .where((line) => line.text.isNotEmpty)
        .map(
          (line) => line.isModel
              ? Content.model([TextPart(line.text)])
              : Content.text(line.text),
        )
        .toList();
    setState(() {
      _lines.add(_ChatLine(text: prompt, isModel: false));
      _busy = true;
      _error = null;
    });
    try {
      String? threadId = _threadId;
      DocumentReference<Map<String, dynamic>>? thread;
      if (widget.user != null) {
        final userChats = ChenuxServices.firestore
            .collection('users')
            .doc(widget.user!.uid)
            .collection('chats');
        thread = threadId == null ? userChats.doc() : userChats.doc(threadId);
        threadId ??= thread.id;
        _threadId = threadId;
        await thread.set({
          'userId': widget.user!.uid,
          'title': prompt.length > 80 ? prompt.substring(0, 80) : prompt,
          'language': widget.language,
          'updatedAt': FieldValue.serverTimestamp(),
          'createdAt': FieldValue.serverTimestamp(),
        }, SetOptions(merge: true));
        await thread.collection('messages').add({
          'userId': widget.user!.uid,
          'senderRole': 'user',
          'text': prompt,
          'modelLabel': '',
          'createdAt': FieldValue.serverTimestamp(),
        });
      }
      String reply;
      String model = 'Curated Guide';
      if (widget.user == null) {
        reply = ChenuxServices.localGuideReply(prompt, widget.language);
      } else {
        final config = await ChenuxServices.firestore
            .collection('app_config')
            .doc('global')
            .get();
        final aiEnabled = config.data()?['aiEnabled'] as bool? ?? true;
        if (!aiEnabled) {
          reply = ChenuxServices.localGuideReply(prompt, widget.language);
          model = 'Curated Guide';
        } else {
          try {
            reply = await ChenuxServices.generateAiReply(
              prompt: prompt,
              history: history,
              language: widget.language,
            );
            model = 'gemini-2.5-flash';
          } on Exception catch (error) {
            if (!mounted) return;
            setState(
              () => _error =
                  'CHENUX AI could not respond: $error. You can continue with the local guide below.',
            );
            reply = ChenuxServices.localGuideReply(prompt, widget.language);
          }
        }
      }
      if (thread != null) {
        await thread.collection('messages').add({
          'userId': widget.user!.uid,
          'senderRole': 'model',
          'text': reply,
          'modelLabel': model,
          'createdAt': FieldValue.serverTimestamp(),
        });
        await thread.update({'updatedAt': FieldValue.serverTimestamp()});
      }
      if (mounted) {
        setState(() => _lines.add(_ChatLine(text: reply, isModel: true)));
        WidgetsBinding.instance.addPostFrameCallback((_) {
          if (_scroll.hasClients) {
            _scroll.animateTo(
              _scroll.position.maxScrollExtent,
              duration: const Duration(milliseconds: 220),
              curve: Curves.easeOut,
            );
          }
        });
      }
    } on FirebaseException catch (error) {
      if (mounted) {
        setState(() => _error = 'Could not save chat: ${error.message}');
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 10, 8, 8),
          child: Row(
            children: [
              const Icon(Icons.auto_awesome, color: Color(0xff12d7ec)),
              const SizedBox(width: 8),
              Expanded(
                child: Text('CHENUX AI', style: theme.textTheme.titleLarge),
              ),
              IconButton(
                tooltip: 'New chat',
                onPressed: _newChat,
                icon: const Icon(Icons.add_comment_outlined),
              ),
            ],
          ),
        ),
        if (!_loaded && widget.user != null)
          const LinearProgressIndicator(minHeight: 2),
        if (_error != null)
          MaterialBanner(
            content: Text(_error!),
            actions: [
              TextButton(
                onPressed: () => setState(() => _error = null),
                child: const Text('Dismiss'),
              ),
            ],
          ),
        Expanded(
          child: _lines.isEmpty
              ? Center(
                  child: Padding(
                    padding: const EdgeInsets.all(28),
                    child: Text(
                      widget.language == 'si'
                          ? 'Kotlin, Python, AI හෝ තාක්ෂණය ගැන සිංහලෙන් හෝ ඉංග්‍රීසියෙන් අසන්න.'
                          : 'Ask about programming, AI, Linux, Android, or technology in English or සිංහල.',
                      textAlign: TextAlign.center,
                      style: theme.textTheme.titleMedium,
                    ),
                  ),
                )
              : ListView.builder(
                  controller: _scroll,
                  padding: const EdgeInsets.all(14),
                  itemCount: _lines.length + (_busy ? 1 : 0),
                  itemBuilder: (context, index) {
                    if (_busy && index == _lines.length) {
                      return const Align(
                        alignment: Alignment.centerLeft,
                        child: Padding(
                          padding: EdgeInsets.all(12),
                          child: CircularProgressIndicator(),
                        ),
                      );
                    }
                    final line = _lines[index];
                    return Align(
                      alignment: line.isModel
                          ? Alignment.centerLeft
                          : Alignment.centerRight,
                      child: Container(
                        constraints: const BoxConstraints(maxWidth: 620),
                        margin: const EdgeInsets.symmetric(vertical: 6),
                        padding: const EdgeInsets.all(14),
                        decoration: BoxDecoration(
                          color: line.isModel
                              ? theme.colorScheme.surface
                              : theme.colorScheme.primaryContainer,
                          borderRadius: BorderRadius.circular(18),
                        ),
                        child: line.isModel
                            ? MarkdownBody(
                                data: line.text,
                                selectable: true,
                                styleSheet: MarkdownStyleSheet(
                                  a: TextStyle(
                                    color: theme.colorScheme.primary,
                                  ),
                                  p: theme.textTheme.bodyLarge?.copyWith(
                                    color: theme.colorScheme.onSurface,
                                  ),
                                ),
                              )
                            : Text(
                                line.text,
                                style: TextStyle(
                                  color: theme.colorScheme.onPrimaryContainer,
                                ),
                              ),
                      ),
                    );
                  },
                ),
        ),
        SafeArea(
          top: false,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(12, 6, 12, 10),
            child: Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _input,
                    minLines: 1,
                    maxLines: 5,
                    textInputAction: TextInputAction.send,
                    onSubmitted: (_) => _send(),
                    decoration: const InputDecoration(
                      hintText: 'Ask CHENUX AI…',
                      contentPadding: EdgeInsets.symmetric(
                        horizontal: 16,
                        vertical: 12,
                      ),
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                IconButton.filled(
                  onPressed: _busy ? null : _send,
                  icon: const Icon(Icons.send_rounded),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _ChatLine {
  const _ChatLine({required this.text, required this.isModel});

  final String text;
  final bool isModel;
}

class ProfileTab extends StatelessWidget {
  const ProfileTab({
    super.key,
    required this.user,
    required this.language,
    required this.isDark,
    required this.onLanguageChanged,
    required this.onThemeChanged,
    required this.onOpenFeature,
  });

  final User? user;
  final String language;
  final bool isDark;
  final ValueChanged<String> onLanguageChanged;
  final ValueChanged<bool> onThemeChanged;
  final ValueChanged<String> onOpenFeature;

  Future<void> _savePreference(
    BuildContext context,
    Map<String, Object> values,
  ) async {
    if (user == null) return;
    try {
      await ChenuxServices.firestore.collection('users').doc(user!.uid).set({
        ...values,
        'updatedAt': FieldValue.serverTimestamp(),
      }, SetOptions(merge: true));
    } on FirebaseException catch (error) {
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Could not save preferences: ${error.message}'),
          ),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return ListView(
      padding: const EdgeInsets.all(18),
      children: [
        Text('Profile & Settings', style: theme.textTheme.headlineMedium),
        const SizedBox(height: 16),
        Card(
          child: ListTile(
            leading: CircleAvatar(
              backgroundImage: user?.photoURL == null
                  ? null
                  : NetworkImage(user!.photoURL!),
              child: user?.photoURL == null
                  ? const Icon(Icons.person_outline)
                  : null,
            ),
            title: Text(user?.displayName ?? 'Guest'),
            subtitle: Text(user?.email ?? 'Offline browsing'),
          ),
        ),
        SwitchListTile(
          value: isDark,
          onChanged: (value) {
            onThemeChanged(value);
            unawaited(_savePreference(context, {'darkTheme': value}));
          },
          title: const Text('Dark theme'),
        ),
        ListTile(
          title: const Text('Language'),
          trailing: DropdownButton<String>(
            value: language,
            items: const [
              DropdownMenuItem(value: 'en', child: Text('English')),
              DropdownMenuItem(value: 'si', child: Text('සිංහල')),
            ],
            onChanged: (value) {
              if (value == null) return;
              onLanguageChanged(value);
              unawaited(_savePreference(context, {'preferredLanguage': value}));
            },
          ),
        ),
        if (user != null) ...[
          ListTile(
            leading: const Icon(Icons.bookmarks_outlined),
            title: const Text('Saved items'),
            onTap: () => onOpenFeature('bookmarks'),
          ),
          ListTile(
            leading: const Icon(Icons.notifications_active_outlined),
            title: const Text('Tech Pulse preferences'),
            onTap: () => onOpenFeature('pulse-preferences'),
          ),
          if (user!.email?.toLowerCase() == adminEmail)
            ListTile(
              leading: const Icon(Icons.admin_panel_settings_outlined),
              title: const Text('Admin Console'),
              onTap: () => onOpenFeature('admin'),
            ),
          const SizedBox(height: 10),
          OutlinedButton.icon(
            onPressed: () async {
              await ChenuxServices.auth.signOut();
            },
            icon: const Icon(Icons.logout),
            label: const Text('Sign out'),
          ),
        ] else
          const Padding(
            padding: EdgeInsets.all(16),
            child: Text('Sign in to sync preferences, saved items and chats.'),
          ),
      ],
    );
  }
}
