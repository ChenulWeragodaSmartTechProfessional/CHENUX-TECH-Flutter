import 'dart:convert';
import 'dart:math';

import 'package:material_ui/material_ui.dart';
import 'package:flutter_markdown/flutter_markdown.dart';
import 'package:flutter/services.dart';
import 'package:image/image.dart' as image;
import 'package:image_picker/image_picker.dart';
import 'package:qr_flutter/qr_flutter.dart';
import 'package:webview_flutter/webview_flutter.dart';

class ToolsScreen extends StatefulWidget {
  const ToolsScreen({super.key});

  @override
  State<ToolsScreen> createState() => _ToolsScreenState();
}

class _ToolsScreenState extends State<ToolsScreen> {
  String? _selected;

  static const _tools = <_ToolInfo>[
    _ToolInfo('qr', 'QR Generator', 'Real scannable QR codes', Icons.qr_code_2),
    _ToolInfo(
      'password',
      'Password Gen',
      'Strong cryptographic keys',
      Icons.password,
    ),
    _ToolInfo(
      'counter',
      'Text Counter',
      'Words, chars & read time',
      Icons.text_fields,
    ),
    _ToolInfo(
      'json',
      'JSON Formatter',
      'Pretty-print & validate',
      Icons.data_object,
    ),
    _ToolInfo(
      'base64',
      'Base64 Codec',
      'Encode & decode UTF-8',
      Icons.enhanced_encryption,
    ),
    _ToolInfo(
      'colorpicker',
      'Color Picker',
      'RGB/HSL live swatches',
      Icons.palette_outlined,
    ),
    _ToolInfo(
      'hex',
      'HEX Converter',
      'HEX ↔ RGB ↔ HSL',
      Icons.color_lens_outlined,
    ),
    _ToolInfo(
      'unit',
      'Unit Converter',
      'Length, temp, data & more',
      Icons.straighten,
    ),
    _ToolInfo(
      'calc',
      'Calculator',
      'Fast expression math',
      Icons.calculate_outlined,
    ),
    _ToolInfo(
      'compress',
      'Img Compressor',
      'Real JPEG quality shrink',
      Icons.compress,
    ),
    _ToolInfo(
      'resize',
      'Img Resizer',
      'Scale with aspect lock',
      Icons.aspect_ratio,
    ),
    _ToolInfo(
      'markdown',
      'Markdown Editor',
      'Live formatted preview',
      Icons.description_outlined,
    ),
    _ToolInfo('html', 'HTML Preview', 'Sandboxed live render', Icons.html),
  ];

  @override
  Widget build(BuildContext context) {
    final selected = _tools.where((tool) => tool.id == _selected).firstOrNull;
    if (selected != null) {
      return Column(
        children: [
          ListTile(
            leading: IconButton(
              tooltip: 'Back to tools',
              onPressed: () => setState(() => _selected = null),
              icon: const Icon(Icons.arrow_back),
            ),
            title: Text(selected.title),
            subtitle: Text(selected.subtitle),
          ),
          Expanded(
            child: _ToolWorkspace(
              key: ValueKey(selected.id),
              toolId: selected.id,
            ),
          ),
        ],
      );
    }
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Text('Tech Tools', style: Theme.of(context).textTheme.headlineMedium),
        const SizedBox(height: 4),
        const Text('13 fast, offline-ready utilities for builders'),
        const SizedBox(height: 16),
        GridView.builder(
          shrinkWrap: true,
          physics: const NeverScrollableScrollPhysics(),
          itemCount: _tools.length,
          gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
            maxCrossAxisExtent: 250,
            mainAxisExtent: 132,
            crossAxisSpacing: 12,
            mainAxisSpacing: 12,
          ),
          itemBuilder: (context, index) {
            final tool = _tools[index];
            return Card(
              clipBehavior: Clip.antiAlias,
              child: InkWell(
                key: ValueKey('tool_card_${tool.id}'),
                onTap: () => setState(() => _selected = tool.id),
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Icon(
                        tool.icon,
                        color: Theme.of(context).colorScheme.primary,
                      ),
                      const Spacer(),
                      Text(
                        tool.title,
                        style: Theme.of(context).textTheme.titleMedium,
                        maxLines: 1,
                      ),
                      Text(
                        tool.subtitle,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                          color: Theme.of(context).colorScheme.onSurfaceVariant,
                        ),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ],
                  ),
                ),
              ),
            );
          },
        ),
      ],
    );
  }
}

class _ToolInfo {
  const _ToolInfo(this.id, this.title, this.subtitle, this.icon);

  final String id;
  final String title;
  final String subtitle;
  final IconData icon;
}

class _ToolWorkspace extends StatefulWidget {
  const _ToolWorkspace({super.key, required this.toolId});

  final String toolId;

  @override
  State<_ToolWorkspace> createState() => _ToolWorkspaceState();
}

class _ToolWorkspaceState extends State<_ToolWorkspace> {
  final _text = TextEditingController();
  final _hexController = TextEditingController(text: '#007BFF');
  final _widthController = TextEditingController(text: '800');
  final _imagePicker = ImagePicker();
  String _output = '';
  String? _error;
  double _quality = 65;
  double _red = 0;
  double _green = 240;
  double _blue = 255;
  String _unitCategory = 'Length';
  int _passwordLength = 16;
  String _password = '';
  Uint8List? _imageBytes;
  int _originalBytes = 0;
  bool _markdownPreview = false;
  bool _uppercase = true;
  bool _lowercase = true;
  bool _digits = true;
  bool _symbols = true;
  String _hexInput = '#007BFF';
  String _expression = '';
  String _calcResult = '0';
  int _targetWidth = 800;
  late final WebViewController _webController;

  @override
  void initState() {
    super.initState();
    _text.text = switch (widget.toolId) {
      'qr' => 'https://chenux.tech',
      'counter' => 'CHENUX TECH builds futuristic technology experiences with AI and creativity.',
      'json' => '{"app":"CHENUX TECH","tools":13,"bilingual":true}',
      'base64' => 'CHENUX TECH',
      'markdown' => '# CHENUX Markdown\n\nBuild **fast** apps with clean architecture.\n\n- AI and technology\n- Bilingual guides',
      'html' => '<style>body{background:#090f1d;color:#f0f6ff;font:16px sans-serif;padding:16px}.card{background:#131d36;border:1px solid #00f0ff;border-radius:14px;padding:16px}h2{color:#00f0ff}</style><div class="card"><h2>CHENUX Live HTML</h2><p>Sandboxed preview (JavaScript disabled).</p></div>',
      _ => '',
    };
    if (widget.toolId == 'password') _password = _generatePassword();
    if (widget.toolId == 'html') {
      _webController = WebViewController()
        ..setJavaScriptMode(JavaScriptMode.disabled)
        ..setNavigationDelegate(
          NavigationDelegate(
            onNavigationRequest: (_) => NavigationDecision.prevent,
          ),
        )
        ..loadHtmlString(_text.text);
    }
  }

  @override
  void dispose() {
    _text.dispose();
    _hexController.dispose();
    _widthController.dispose();
    super.dispose();
  }

  String _generatePassword() {
    final chars = StringBuffer();
    if (_uppercase) chars.write('ABCDEFGHIJKLMNOPQRSTUVWXYZ');
    if (_lowercase) chars.write('abcdefghijklmnopqrstuvwxyz');
    if (_digits) chars.write('0123456789');
    if (_symbols) chars.write(r'!@#$%^&*()-_=+[]{}');
    final pool = chars.toString().isEmpty
        ? 'abcdefghijklmnopqrstuvwxyz0123456789'
        : chars.toString();
    final random = Random.secure();
    return List.generate(
      _passwordLength,
      (_) => pool[random.nextInt(pool.length)],
    ).join();
  }

  void _perform(void Function() action) {
    setState(() {
      _error = null;
      _output = '';
      try {
        action();
      } on FormatException catch (error) {
        _error = error.message.toString();
      } on ArgumentError catch (error) {
        _error = error.message?.toString() ?? 'Invalid input.';
      }
    });
  }

  Future<void> _pickImage() async {
    final picked = await _imagePicker.pickImage(source: ImageSource.gallery);
    if (picked == null) return;
    final bytes = await picked.readAsBytes();
    setState(() {
      _originalBytes = bytes.length;
      _imageBytes = bytes;
      _error = null;
    });
  }

  Uint8List? get _processedImage {
    if (_imageBytes == null) return null;
    final decoded = image.decodeImage(_imageBytes!);
    if (decoded == null) return null;
    if (widget.toolId == 'resize') {
      return Uint8List.fromList(
        image.encodeJpg(
          image.copyResize(
            decoded,
            width: _targetWidth.clamp(64, 2400).toInt(),
          ),
          quality: 90,
        ),
      );
    }
    return Uint8List.fromList(
      image.encodeJpg(
        decoded,
        quality: _quality.round().clamp(10, 100).toInt(),
      ),
    );
  }

  Widget _field({
    String? label,
    int minLines = 1,
    bool mono = false,
    TextInputType? keyboardType,
  }) => TextField(
    controller: _text,
    minLines: minLines,
    maxLines: minLines == 1 ? 1 : 8,
    keyboardType: keyboardType,
    style: mono ? const TextStyle(fontFamily: 'JetBrainsMono') : null,
    onChanged: (_) {
      if (widget.toolId == 'html') {
        _webController.loadHtmlString(_text.text);
      }
      setState(() {});
    },
    decoration: InputDecoration(labelText: label),
  );

  Widget _result(String value) => SelectableText(
    value,
    style: const TextStyle(fontFamily: 'JetBrainsMono'),
  );

  @override
  Widget build(BuildContext context) {
    final body = switch (widget.toolId) {
      'qr' => _qrTool(),
      'password' => _passwordTool(),
      'counter' => _counterTool(),
      'json' => _jsonTool(),
      'base64' => _base64Tool(),
      'colorpicker' => _colorPickerTool(),
      'hex' => _hexTool(),
      'unit' => _unitTool(),
      'calc' => _calculatorTool(),
      'compress' => _imageTool(resize: false),
      'resize' => _imageTool(resize: true),
      'markdown' => _markdownTool(),
      'html' => _htmlTool(),
      _ => const Text('Unknown tool'),
    };
    return SingleChildScrollView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Card(
            child: Padding(padding: const EdgeInsets.all(16), child: body),
          ),
          if (_error != null) ...[
            const SizedBox(height: 10),
            Text(
              _error!,
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          ],
          if (_output.isNotEmpty && widget.toolId != 'resize') ...[
            const SizedBox(height: 12),
            Card(
              child: Padding(
                padding: const EdgeInsets.all(14),
                child: _result(_output),
              ),
            ),
          ],
        ],
      ),
    );
  }

  Widget _qrTool() => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      _field(label: 'URL or text (max 120 characters)'),
      const SizedBox(height: 16),
      if (_text.text.isNotEmpty)
        Center(
          child: Container(
            color: Colors.white,
            padding: const EdgeInsets.all(12),
            child: QrImageView(
              data: _text.text.substring(0, min(120, _text.text.length)),
              size: 220,
              version: QrVersions.auto,
              backgroundColor: Colors.white,
            ),
          ),
        ),
      const SizedBox(height: 8),
      const Text('Real scannable QR • ISO/IEC 18004'),
    ],
  );

  Widget _passwordTool() {
    final poolSize =
        (_uppercase ? 26 : 0) +
        (_lowercase ? 26 : 0) +
        (_digits ? 10 : 0) +
        (_symbols ? 19 : 0);
    final entropy = (_passwordLength * log(max(2, poolSize)) / ln2).round();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(
          _password,
          style: const TextStyle(fontFamily: 'JetBrainsMono', fontSize: 17),
        ),
        const SizedBox(height: 8),
        Text('Length: $_passwordLength'),
        Slider(
          value: _passwordLength.toDouble(),
          min: 8,
          max: 40,
          divisions: 32,
          label: '$_passwordLength',
          onChanged: (value) => setState(() {
            _passwordLength = value.round();
            _password = _generatePassword();
          }),
        ),
        Wrap(
          spacing: 8,
          children: [
            _check('A-Z', _uppercase, (v) => _uppercase = v),
            _check('a-z', _lowercase, (v) => _lowercase = v),
            _check('0-9', _digits, (v) => _digits = v),
            _check('#@!', _symbols, (v) => _symbols = v),
          ],
        ),
        Wrap(
          spacing: 8,
          children: [
            FilledButton(
              onPressed: () => setState(() => _password = _generatePassword()),
              child: const Text('Regenerate'),
            ),
            OutlinedButton(
              onPressed: () => _copy(_password),
              child: const Text('Copy'),
            ),
          ],
        ),
        Text('Entropy estimate: $entropy bits'),
      ],
    );
  }

  Widget _check(String label, bool value, ValueChanged<bool> setValue) =>
      FilterChip(
        label: Text(label),
        selected: value,
        onSelected: (next) => setState(() {
          setValue(next);
          _password = _generatePassword();
        }),
      );

  Widget _counterTool() {
    final value = _text.text;
    final words = value.trim().isEmpty
        ? 0
        : value.trim().split(RegExp(r'\s+')).length;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _field(label: 'Paste or type text', minLines: 5),
        const SizedBox(height: 12),
        Wrap(
          spacing: 16,
          runSpacing: 12,
          children: [
            _metric('Words', '$words'),
            _metric('Characters', '${value.length}'),
            _metric(
              'No spaces',
              '${value.replaceAll(RegExp(r'\s'), '').length}',
            ),
            _metric(
              'Sentences',
              '${value.split(RegExp(r'[.!?]+')).where((s) => s.trim().isNotEmpty).length}',
            ),
            _metric(
              'Paragraphs',
              '${value.split(RegExp(r'\n+')).where((s) => s.trim().isNotEmpty).length}',
            ),
            _metric('Read time', '${max(1, (words + 199) ~/ 200)} min'),
          ],
        ),
      ],
    );
  }

  Widget _metric(String label, String value) => SizedBox(
    width: 100,
    child: Column(
      children: [
        Text(value, style: Theme.of(context).textTheme.titleLarge),
        Text(label, textAlign: TextAlign.center),
      ],
    ),
  );

  Widget _jsonTool() => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      _field(label: 'JSON Input', minLines: 5, mono: true),
      Wrap(
        spacing: 8,
        children: [
          FilledButton(
            onPressed: () => _perform(() {
              _output = const JsonEncoder.withIndent('  ')
                  .convert(jsonDecode(_text.text));
            }),
            child: const Text('Format'),
          ),
          OutlinedButton(
            onPressed: () => _perform(() {
              _output = jsonEncode(jsonDecode(_text.text));
            }),
            child: const Text('Minify'),
          ),
          IconButton(
            tooltip: 'Copy output',
            onPressed: () => _copy(_output),
            icon: const Icon(Icons.copy),
          ),
        ],
      ),
    ],
  );

  Widget _base64Tool() => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      _field(label: 'Text or Base64', minLines: 3),
      Wrap(
        spacing: 8,
        children: [
          FilledButton(
            onPressed: () => _perform(
              () => _output = base64.encode(utf8.encode(_text.text)),
            ),
            child: const Text('Encode'),
          ),
          OutlinedButton(
            onPressed: () => _perform(
              () => _output = utf8.decode(base64.decode(_text.text.trim())),
            ),
            child: const Text('Decode'),
          ),
          IconButton(
            tooltip: 'Copy output',
            onPressed: () => _copy(_output),
            icon: const Icon(Icons.copy),
          ),
        ],
      ),
    ],
  );

  Widget _colorPickerTool() {
    final r = _red.round().clamp(0, 255).toInt();
    final g = _green.round().clamp(0, 255).toInt();
    final b = _blue.round().clamp(0, 255).toInt();
    final color = Color.fromARGB(255, r, g, b);
    final hsl = HSLColor.fromColor(color);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Container(
          height: 100,
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(14),
          ),
        ),
        const SizedBox(height: 10),
        Text(
          '#${color.toARGB32().toRadixString(16).substring(2).toUpperCase()}',
        ),
        Text(
          'rgb($r, $g, $b)  •  hsl(${hsl.hue.round()}°, ${(hsl.saturation * 100).round()}%, ${(hsl.lightness * 100).round()}%)',
        ),
        _slider('Red', _red, (value) => _red = value),
        _slider('Green', _green, (value) => _green = value),
        _slider('Blue', _blue, (value) => _blue = value),
      ],
    );
  }

  Widget _slider(String label, double value, ValueChanged<double> setValue) =>
      Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('$label: ${value.round()}'),
          Slider(
            value: value,
            min: 0,
            max: 255,
            divisions: 255,
            onChanged: (next) => setState(() => setValue(next)),
          ),
        ],
      );

  Widget _hexTool() {
    final clean = _hexInput.replaceFirst('#', '');
    final valid = RegExp(r'^[0-9a-fA-F]{6}$').hasMatch(clean);
    final rgb = valid
        ? [
            0,
            2,
            4,
          ].map((i) => int.parse(clean.substring(i, i + 2), radix: 16)).toList()
        : const <int>[];
    final hsl = valid
        ? HSLColor.fromColor(Color.fromARGB(255, rgb[0], rgb[1], rgb[2]))
        : null;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        TextField(
          decoration: const InputDecoration(
            labelText: 'HEX color (e.g. #007BFF)',
          ),
          controller: _hexController,
          onChanged: (value) => setState(() => _hexInput = value),
        ),
        const SizedBox(height: 12),
        if (valid) ...[
          Container(
            height: 58,
            decoration: BoxDecoration(
              color: Color.fromARGB(255, rgb[0], rgb[1], rgb[2]),
              borderRadius: BorderRadius.circular(12),
            ),
          ),
          const SizedBox(height: 8),
          Text('RGB: rgb(${rgb[0]}, ${rgb[1]}, ${rgb[2]})'),
          Text(
            'HSL: hsl(${hsl!.hue.round()}°, ${(hsl.saturation * 100).round()}%, ${(hsl.lightness * 100).round()}%)',
          ),
          Text('Color(0xFF${clean.toUpperCase()})'),
          TextButton(
            onPressed: () => _copy('rgb(${rgb[0]}, ${rgb[1]}, ${rgb[2]})'),
            child: const Text('Copy RGB'),
          ),
        ] else
          const Text('Enter a valid six-digit HEX color.'),
      ],
    );
  }

  Widget _unitTool() {
    final value = double.tryParse(_text.text) ?? 100;
    final results = switch (_unitCategory) {
      'Length' => [
        '$value m = ${(value / 1000).toStringAsFixed(3)} km',
        '$value m = ${(value * 3.28084).toStringAsFixed(2)} ft',
        '$value m = ${(value * 39.3701).toStringAsFixed(2)} in',
        '$value km = ${(value * 0.621371).toStringAsFixed(3)} miles',
      ],
      'Weight' => [
        '$value kg = ${(value * 2.20462).toStringAsFixed(2)} lb',
        '$value kg = ${(value * 1000).toStringAsFixed(1)} g',
        '$value lb = ${(value * 0.453592).toStringAsFixed(3)} kg',
      ],
      'Temp' => [
        '$value °C = ${(value * 9 / 5 + 32).toStringAsFixed(2)} °F',
        '$value °C = ${(value + 273.15).toStringAsFixed(2)} K',
        '$value °F = ${((value - 32) * 5 / 9).toStringAsFixed(2)} °C',
      ],
      _ => [
        '$value MB = ${(value * 1024).toStringAsFixed(2)} KB',
        '$value MB = ${(value / 1024).toStringAsFixed(4)} GB',
        '$value GB = ${(value * 1024).toStringAsFixed(2)} MB',
        '$value GB = ${(value / 1024).toStringAsFixed(4)} TB',
      ],
    };
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Wrap(
          spacing: 8,
          children: ['Length', 'Weight', 'Temp', 'Data']
              .map(
                (category) => ChoiceChip(
                  label: Text(category),
                  selected: _unitCategory == category,
                  onSelected: (_) => setState(() => _unitCategory = category),
                ),
              )
              .toList(),
        ),
        const SizedBox(height: 12),
        _field(
          label: 'Value',
          keyboardType: const TextInputType.numberWithOptions(
            decimal: true,
            signed: true,
          ),
        ),
        const SizedBox(height: 12),
        ...results.map(
          (line) => Padding(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: Text(line),
          ),
        ),
      ],
    );
  }

  Widget _calculatorTool() {
    const buttons = [
      ['C', '⌫', '%', '÷'],
      ['7', '8', '9', '×'],
      ['4', '5', '6', '−'],
      ['1', '2', '3', '+'],
      ['0', '.', '00', '='],
    ];
    return Column(
      children: [
        Container(
          width: double.infinity,
          padding: const EdgeInsets.all(18),
          decoration: BoxDecoration(
            color: const Color(0xff070c17),
            borderRadius: BorderRadius.circular(14),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              Text(_expression),
              Text(
                _calcResult,
                style: Theme.of(context).textTheme.headlineMedium
                    ?.copyWith(color: const Color(0xff7bf2ff)),
              ),
            ],
          ),
        ),
        for (final row in buttons)
          Row(
            children: row.map((label) {
              return Expanded(
                child: Padding(
                  padding: const EdgeInsets.all(3),
                  child: SizedBox(
                    height: 50,
                    child: FilledButton.tonal(
                      onPressed: () => _pressCalculator(label),
                      style: FilledButton.styleFrom(
                        backgroundColor: label == '='
                            ? Theme.of(context).colorScheme.primary
                            : null,
                      ),
                      child: Text(
                        label,
                        style: TextStyle(
                          color: label == '='
                              ? Theme.of(context).colorScheme.onPrimary
                              : null,
                        ),
                      ),
                    ),
                  ),
                ),
              );
            }).toList(),
          ),
      ],
    );
  }

  void _pressCalculator(String key) {
    setState(() {
      switch (key) {
        case 'C':
          _expression = '';
          _calcResult = '0';
        case '⌫':
          if (_expression.isNotEmpty) {
            _expression = _expression.substring(0, _expression.length - 1);
          }
        case '=':
          try {
            final value = _ExpressionParser(_expression).parse();
            if (!value.isFinite) {
              throw const FormatException('Result is not finite.');
            }
            _calcResult = value == value.roundToDouble()
                ? value.toInt().toString()
                : value.toStringAsPrecision(8);
          } on FormatException {
            _calcResult = 'Error';
          }
        case '%':
          try {
            _calcResult = (_ExpressionParser(_expression).parse() / 100)
                .toString();
          } on FormatException {
            _calcResult = 'Error';
          }
        default:
          _expression += key;
      }
    });
  }

  Widget _imageTool({required bool resize}) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      FilledButton.icon(
        onPressed: _pickImage,
        icon: const Icon(Icons.photo_library_outlined),
        label: const Text('Pick an image (local only)'),
      ),
      if (resize)
        TextField(
          keyboardType: TextInputType.number,
          decoration: const InputDecoration(
            labelText: 'Target width (px, aspect locked)',
          ),
          controller: _widthController,
          onChanged: (value) =>
              setState(() => _targetWidth = int.tryParse(value) ?? 800),
        )
      else ...[
        Text('JPEG quality: ${_quality.round()}%'),
        Slider(
          value: _quality,
          min: 15,
          max: 100,
          divisions: 85,
          onChanged: (value) => setState(() => _quality = value),
        ),
      ],
      if (_imageBytes != null) ...[
        Builder(
          builder: (context) {
            final processed = _processedImage;
            if (processed == null) {
              return const Text('This image format could not be decoded.');
            }
            if (resize) {
              return Image.memory(processed, height: 230, fit: BoxFit.contain);
            }
            final saved =
                ((_originalBytes - processed.length) * 100 / _originalBytes)
                    .round();
            return Column(
              children: [
                Text(
                  'Original: ${(_originalBytes / 1024).toStringAsFixed(1)} KB → ${(processed.length / 1024).toStringAsFixed(1)} KB ($saved% smaller)',
                ),
                Image.memory(processed, height: 230, fit: BoxFit.contain),
              ],
            );
          },
        ),
        if (resize)
          Text(
            'Original: ${_imageBytes!.length} bytes • resized preview shown above',
          ),
      ] else
        Text(
          resize
              ? 'Choose an image to resize while preserving its aspect ratio.'
              : 'Choose an image to preview JPEG compression.',
        ),
    ],
  );

  Widget _markdownTool() => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      SegmentedButton<bool>(
        segments: const [
          ButtonSegment(value: false, label: Text('Write')),
          ButtonSegment(value: true, label: Text('Preview')),
        ],
        selected: {_markdownPreview},
        onSelectionChanged: (selection) =>
            setState(() => _markdownPreview = selection.first),
      ),
      const SizedBox(height: 12),
      if (_markdownPreview)
        MarkdownBody(data: _text.text, selectable: true)
      else
        _field(label: 'Markdown', minLines: 8, mono: true),
    ],
  );

  Widget _htmlTool() => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      _field(
        label: 'HTML / CSS (JavaScript disabled)',
        minLines: 6,
        mono: true,
      ),
      const SizedBox(height: 12),
      const Text('Sandboxed live preview'),
      const SizedBox(height: 8),
      SizedBox(height: 260, child: WebViewWidget(controller: _webController)),
    ],
  );

  Future<void> _copy(String value) async {
    if (value.isEmpty) return;
    await Clipboard.setData(ClipboardData(text: value));
    if (!mounted) return;
    ScaffoldMessenger.of(context)
        .showSnackBar(const SnackBar(content: Text('Copied to clipboard.')));
  }
}

class _ExpressionParser {
  _ExpressionParser(this.input);

  final String input;
  int _position = 0;

  double parse() {
    final value = _expression();
    _spaces();
    if (_position != input.length) {
      throw const FormatException('Invalid expression.');
    }
    return value;
  }

  double _expression() {
    var value = _term();
    while (true) {
      _spaces();
      if (_take('+')) {
        value += _term();
      } else if (_take('-')) {
        value -= _term();
      } else {
        return value;
      }
    }
  }

  double _term() {
    var value = _factor();
    while (true) {
      _spaces();
      if (_take('*')) {
        value *= _factor();
      } else if (_take('/')) {
        final divisor = _factor();
        if (divisor == 0) throw const FormatException('Cannot divide by zero.');
        value /= divisor;
      } else {
        return value;
      }
    }
  }

  double _factor() {
    _spaces();
    if (_take('+')) return _factor();
    if (_take('-')) return -_factor();
    if (_take('(')) {
      final value = _expression();
      _spaces();
      if (!_take(')')) {
        throw const FormatException('Missing closing parenthesis.');
      }
      return value;
    }
    final start = _position;
    while (_position < input.length &&
        (RegExp(r'[0-9.]').hasMatch(input[_position]))) {
      _position++;
    }
    if (start == _position) {
      throw const FormatException('Enter a valid expression.');
    }
    final value = double.tryParse(input.substring(start, _position));
    if (value == null) throw const FormatException('Enter a valid number.');
    return value;
  }

  void _spaces() {
    while (_position < input.length && input[_position].trim().isEmpty) {
      _position++;
    }
  }

  bool _take(String character) {
    if (_position < input.length && input[_position] == character) {
      _position++;
      return true;
    }
    return false;
  }
}
