import 'package:dio/dio.dart';

import '../../../core/native_bridge.dart';
import 'service_model.dart';

class ServiceApi {
  ServiceApi(CatalogueSession session, void Function() onUnauthorized)
    : _dio = Dio(
        BaseOptions(
          baseUrl: session.baseUrl,
          connectTimeout: const Duration(seconds: 10),
          receiveTimeout: const Duration(seconds: 10),
          headers: {'Authorization': 'Bearer ${session.token}'},
        ),
      ) {
    _dio.interceptors.add(
      InterceptorsWrapper(
        onError: (error, handler) {
          if (error.response?.statusCode == 401) onUnauthorized();
          handler.next(error);
        },
      ),
    );
  }

  final Dio _dio;

  Future<({List<ServiceModel> items, int page, int totalPages})> list(
    String query,
    int page,
  ) async {
    final response = await _dio.get<Map<String, dynamic>>(
      'services',
      queryParameters: {'q': query, 'page': page},
    );
    final data = response.data!;
    return (
      items: (data['items'] as List)
          .map((item) => ServiceModel.fromJson(item as Map<String, dynamic>))
          .toList(),
      page: data['page'] as int,
      totalPages: data['totalPages'] as int,
    );
  }

  Future<ServiceModel> get(String id) async => ServiceModel.fromJson(
    (await _dio.get<Map<String, dynamic>>('services/$id')).data!,
  );

  Future<ServiceModel> create(Map<String, dynamic> body) async =>
      ServiceModel.fromJson(
        (await _dio.post<Map<String, dynamic>>('services', data: body)).data!,
      );

  Future<ServiceModel> update(String id, Map<String, dynamic> body) async =>
      ServiceModel.fromJson(
        (await _dio.put<Map<String, dynamic>>(
          'services/$id',
          data: body,
        )).data!,
      );

  Future<ServiceModel> setActive(String id, bool active) async =>
      ServiceModel.fromJson(
        (await _dio.patch<Map<String, dynamic>>(
          'services/$id/active',
          data: {'active': active},
        )).data!,
      );
}
