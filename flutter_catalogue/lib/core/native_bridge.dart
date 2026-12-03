import 'package:flutter/services.dart';

class CatalogueSession {
  const CatalogueSession({
    required this.token,
    required this.baseUrl,
    required this.role,
  });

  final String token;
  final String baseUrl;
  final String role;

  factory CatalogueSession.fromMap(Map<dynamic, dynamic> map) =>
      CatalogueSession(
        token: map['token'] as String,
        baseUrl: map['baseUrl'] as String,
        role: map['role'] as String,
      );
}

class NativeBridge {
  static const channel = MethodChannel('serveeasy/catalogue');
  static const statusChannel = EventChannel('serveeasy/host_status');

  Stream<HostStatus> watchHostStatus() => statusChannel
      .receiveBroadcastStream()
      .map((value) => HostStatus.fromMap(value as Map<dynamic, dynamic>));

  Future<CatalogueSession?> getSession() async {
    try {
      final result = await channel.invokeMethod<Map<dynamic, dynamic>>(
        'getSession',
      );
      return result == null ? null : CatalogueSession.fromMap(result);
    } on MissingPluginException {
      return null;
    }
  }

  Future<void> serviceChanged() async {
    try {
      await channel.invokeMethod<void>('serviceChanged');
    } on MissingPluginException {
      // Standalone Flutter has no Android host to notify.
    }
  }

  Future<void> unauthorized() async {
    try {
      await channel.invokeMethod<void>('unauthorized');
    } on MissingPluginException {
      // Standalone Flutter clears its in-memory session itself.
    }
  }

  Future<bool?> isConnected() async {
    try {
      return await channel.invokeMethod<bool>('isConnected');
    } on MissingPluginException {
      return null;
    }
  }

  Future<int?> pendingCount() async {
    try {
      return await channel.invokeMethod<int>('getPendingCount');
    } on MissingPluginException {
      return null;
    }
  }
}

class HostStatus {
  const HostStatus({required this.connected, required this.pending});

  final bool connected;
  final int pending;

  factory HostStatus.fromMap(Map<dynamic, dynamic> map) => HostStatus(
    connected: map['connected'] as bool,
    pending: map['pending'] as int,
  );
}
