import 'package:flutter/material.dart';

ThemeData catalogueTheme(Brightness brightness) {
  const scheme = ColorScheme.light(
    primary: Color(0xFF1D5B42),
    onPrimary: Colors.white,
    primaryContainer: Color(0xFFDDF3E5),
    onPrimaryContainer: Color(0xFF123B27),
    secondary: Color(0xFF5E6D64),
    onSecondary: Colors.white,
    surface: Colors.white,
    onSurface: Color(0xFF1C2420),
    surfaceContainerLowest: Colors.white,
    surfaceContainerLow: Colors.white,
    surfaceContainer: Colors.white,
    surfaceContainerHigh: Color(0xFFF7FAF8),
    surfaceContainerHighest: Color(0xFFF0F4F1),
    outline: Color(0xFF738078),
    outlineVariant: Color(0xFFD9E4DC),
  );
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: Colors.white,
    appBarTheme: const AppBarTheme(
      backgroundColor: Colors.white,
      surfaceTintColor: Colors.transparent,
    ),
    inputDecorationTheme: InputDecorationTheme(
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
    ),
    cardTheme: CardThemeData(
      color: scheme.surface,
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: scheme.outlineVariant),
      ),
    ),
  );
}

class AppBackground extends StatelessWidget {
  const AppBackground({required this.child, super.key});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return ColoredBox(color: Colors.white, child: child);
  }
}
