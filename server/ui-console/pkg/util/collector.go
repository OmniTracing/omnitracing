package util

// MapKeys 获取Map key数组
func MapKeys[K comparable, V any](m map[K]V) []K {
	keys := make([]K, 0, len(m))
	for k := range m {
		keys = append(keys, k)
	}
	return keys
}

// Distinct 去重
func Distinct[T comparable](slice []T) []T {
	if len(slice) == 0 {
		return slice
	}

	seen := make(map[T]interface{})
	result := make([]T, 0, len(slice))

	for _, item := range slice {
		if _, exists := seen[item]; !exists {
			seen[item] = nil
			result = append(result, item)
		}
	}
	return result
}

// list是否包含
func Contain[T comparable](slice []T, item T) bool {
	if len(slice) == 0 {
		return false
	}
	for _, s := range slice {
		if s == item {
			return true
		}
	}
	return false
}

// 结构体slice
func SliceMap[T any, R any](list []T, f func(T) R) []R {
	res := make([]R, 0, len(list))
	for _, v := range list {
		res = append(res, f(v))
	}
	return res
}
