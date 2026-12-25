import 'package:chenuxtech/app.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  SharedPreferences.setMockInitialValues({});

  testWidgets('offline home exposes original CHENUX content', (tester) async {
    await tester.pumpWidget(
      const ChenuxApp(firebaseSetupError: 'Firebase setup required'),
    );
    await tester.pump(const Duration(seconds: 1));

    expect(find.text('CHENUX TECH'), findsWidgets);

    await tester.tap(find.text('News'));
    await tester.pump(const Duration(milliseconds: 500));
    expect(find.text('Tech News'), findsOneWidget);
    final articleTitle = find.textContaining('AI කියන්නේ මොකක්ද?');
    await tester.ensureVisible(articleTitle);
    await tester.pump();
    expect(articleTitle, findsOneWidget);
  });

  testWidgets('tools tab provides all thirteen offline utilities', (
    tester,
  ) async {
    await tester.pumpWidget(
      const ChenuxApp(firebaseSetupError: 'Firebase setup required'),
    );
    await tester.pump(const Duration(seconds: 1));
    await tester.tap(find.text('Tools'));
    await tester.pump(const Duration(milliseconds: 500));

    expect(
      find.text('13 fast, offline-ready utilities for builders'),
      findsOneWidget,
    );
    expect(find.byKey(const ValueKey('tool_card_qr')), findsOneWidget);
    final htmlCard = find.byKey(const ValueKey('tool_card_html'));
    await tester.ensureVisible(htmlCard);
    await tester.pump();
    expect(htmlCard, findsOneWidget);

    final jsonCard = find.byKey(const ValueKey('tool_card_json'));
    await tester.ensureVisible(jsonCard);
    await tester.pump();
    await tester.tap(jsonCard);
    await tester.pump(const Duration(milliseconds: 500));
    expect(find.text('JSON Formatter'), findsOneWidget);
    expect(find.text('Format'), findsOneWidget);
  });
}
